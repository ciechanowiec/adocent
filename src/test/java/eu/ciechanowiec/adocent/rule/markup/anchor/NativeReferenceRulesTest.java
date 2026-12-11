package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class NativeReferenceRulesTest {

    private static final String TARGETS = "\n\n[[dates]]\n== Payment Dates\n\n[appendix]\n[[terms]]\n== Extra Terms\n";

    private final Language language;

    NativeReferenceRulesTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See the section xref:dates[].", "See the section xref:#dates[*Payment Dates*].",
            "See the section xref:#dates[Payment Dates].",
            "See the xref:#dates[Payment\nDates] section.", "See the appendix xref:#terms[].",
            "See the xref:#terms[Extra Terms] appendix.", "See xref:#dates[the schedule].",
            ". xref:#dates[]\n. xref:#terms[]", "xref:#dates[], xref:#terms[]"
        }
    )
    void preservesSupportedTitlesConciseWordingAndRealReferenceLists(String prose, @TempDir Path root) {
        assertEquals(List.of(), new SectionReferenceQualifier().findings(parsed(root, prose + TARGETS)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See xref:dates[].", "See xref:#dates[Payment Dates].", "See xref:#dates[Payment\nDates].",
            "See the chapter xref:#dates[].", "See the appendix xref:#dates[].",
            "See the section xref:#terms[].", "See the appendix xref:#terms[] appendix.",
            "xref:#dates[]", "|===\n|xref:#dates[]\n|===",
            ". xref:#dates[]\n. This item contains prose."
        }
    )
    void reportsMissingDuplicatedAndWrongTargetQualifiers(String prose, @TempDir Path root) {
        List<Finding> found = new SectionReferenceQualifier().findings(parsed(root, prose + TARGETS));
        assertEquals(1, found.size(), prose);
        assertTrue(found.getFirst().message().contains(this.phrase("needs a qualifier", "wymaga słowa określającego")));
    }

    @Test
    void retainsEachNativeReferenceItemExtent(@TempDir Path root) {
        ParsedDocument document = parsed(root, ". xref:#dates[]\n. xref:#terms[]" + TARGETS);
        ReferenceParagraphs contexts = new ReferenceParagraphs(document);
        assertEquals(
            List.of("3:xref:#dates[]", "4:xref:#terms[]"), contexts.all().stream()
                .map(paragraph -> paragraph.fragment().firstLine() + ":" + paragraph.fragment().raw()).toList()
        );
        assertEquals(
            List.of("3", "3"), contexts.all().stream()
                .map(
                    paragraph -> contexts.group(paragraph).map(group -> String.valueOf(group.position())).orElse(
                        "absent"
                    )
                ).toList(), document.facts().structure().toString()
        );
    }

    @Test
    void preservesTechnicalTitleSpellingAndRecognizesItsWholeDisplay(@TempDir Path root) {
        String target = "\n\n[[name]]\n== `HTTP_SERVER`\n";
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    "See the section xref:#name[`HTTP_SERVER`]." + target
                )
            )
        );
        assertEquals(
            1, new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    "See xref:#name[`HTTP_SERVER`]." + target
                )
            ).size()
        );
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    "See xref:#name[HTTPSERVER]." + target
                )
            )
        );
    }

    @Test
    void preservesLiteralDirectionalNames(@TempDir Path root) {
        assertEquals(
            List.of(), new ReferenceLocality().findings(
                parsed(
                    root,
                    "See xref:#title[Above].\n\n[[title]]\n== Above\n"
                )
            )
        );
        assertEquals(
            List.of(), new ReferenceLocality().findings(
                parsed(
                    root,
                    "[[above]]The operator is named above.\n\nSee xref:#above[above]."
                )
            )
        );
    }

    @Test
    void resolvesNaturalTitlesButKeepsExplicitFragmentsExact(@TempDir Path root) {
        ParsedDocument natural = parsed(root, "See the section xref:Payment Dates[]." + TARGETS);
        assertEquals(List.of(), new XrefTargets().findings(natural));
        assertEquals(List.of(), new SectionReferenceQualifier().findings(natural));
        assertEquals(1, new XrefTargets().findings(parsed(root, "See xref:#Payment Dates[]." + TARGETS)).size());
    }

    @Test
    void doesNotJoinAReferenceAcrossParagraphBoundaries(@TempDir Path root) {
        ParsedDocument document = parsed(root, "See xref:#missing[the\n\nother paragraph]." + TARGETS);
        assertEquals(List.of(), new XrefTargets().findings(document));
        assertEquals(List.of(), document.document().markup().references());
    }

    @Test
    void keepsAQualifierWithinItsNativeCell(@TempDir Path root) {
        String cell = "[cols=\"a,a\"]\n|===\n|See xref:#dates[Payment\nDates]. |section\n|===";
        List<Finding> findings = new SectionReferenceQualifier().findings(parsed(root, cell + TARGETS));
        assertEquals(1, findings.size());
        assertEquals(5, findings.getFirst().span().startLine());
        assertEquals(6, findings.getFirst().span().startColumn());
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    cell.replace("Dates]. |section", "Dates] section. |Details") + TARGETS
                )
            )
        );
    }

    @Test
    @SneakyThrows
    void distinguishesRepeatedIncludeOccurrencesForContainingHeadings(@TempDir Path root) {
        Files.writeString(root.resolve("reference.adoc"), "See xref:#first[the first section].\n");
        ParsedDocument document = parsed(
            root, """
                [[first]]
                == First

                include::reference.adoc[]

                [[second]]
                == Second

                include::reference.adoc[]
                """
        );
        List<Finding> findings = new SelfReference().findings(document);
        assertEquals(1, findings.size());
        assertEquals(Path.of("reference.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(5, findings.getFirst().span().startColumn());
    }

    @Test
    @SneakyThrows
    void keepsWholeParagraphOwnershipAcrossAnInclude(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), this.nativeText("xref:#dates[Payment\nDates] section.\n"));
        ParsedDocument accepted = parsed(root, "See the\ninclude::part.adoc[]" + TARGETS);
        assertEquals(List.of(), new SectionReferenceQualifier().findings(accepted));
        Files.writeString(root.resolve("part.adoc"), "xref:#dates[Payment\nDates].\n");
        Finding found = new SectionReferenceQualifier().findings(
            parsed(root, "See the\ninclude::part.adoc[]" + TARGETS)
        ).getFirst();
        assertEquals(Path.of("part.adoc"), found.span().path());
        assertEquals(1, found.span().startLine());
        assertEquals(1, found.span().startColumn());
    }

    @Test
    @SneakyThrows
    void checksSuppliedLocalTargetsWithoutFollowingTheirOutgoingReferences(@TempDir Path root) {
        Files.writeString(root.resolve("other.adoc"), "= Other\n\n" + TARGETS + "\nSee xref:book.adoc#dates[].\n");
        ParsedDocument document = parsed(
            root, """
                See the section xref:other.adoc#dates[Payment Dates].
                See the appendix xref:other.adoc#terms[]."""
        );
        assertEquals(1, document.facts().structure().references().documents().size());
        assertEquals(List.of(), new SectionReferenceQualifier().findings(document));
        List<Finding> changed = new SectionReferenceQualifier().findings(
            parsed(
                root,
                "See xref:other.adoc#dates[Payment Dates].\nSee the section xref:other.adoc#terms[]."
            )
        );
        assertEquals(2, changed.size());
        assertEquals(3, changed.getFirst().span().startLine());
        assertEquals(5, changed.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[[dates]]\n\n== Payment Dates", "[[dates]]\n// Gap\n== Payment Dates",
            "[[amount]]\nThe amount is fixed.", "[[amount]] The amount is fixed.", "The amount is fixed.[[amount]]"}
    )
    void rejectsNonadjacentAnchorPlacement(String prose, @TempDir Path root) {
        assertEquals(1, new AnchorFormat().findings(parsed(root, prose)).size());
    }

    @Test
    void usesNativeSectionKindDespiteNoncanonicalPlacement(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, """
                See the section xref:#dates[].

                [[dates]]

                == Payment Dates

                See xref:#dates[Payment
                Dates].

                [[amount]]The amount is fixed.

                See xref:#amount[the amount].
                """
        );
        assertEquals(List.of(), new AnchorReferenceText().findings(document));
        List<Finding> self = new SelfReference().findings(document);
        assertEquals(1, self.size());
        assertEquals(9, self.getFirst().span().startLine());
        assertEquals(5, self.getFirst().span().startColumn());
        assertEquals(1, new AnchorFormat().findings(document).size());
    }

    @Test
    void retainsWrappedNonsectionTextAndRejectsWhitespaceOnlyText(@TempDir Path root) {
        ParsedDocument control = parsed(root, "[[żółć]]A defined term.\n\nSee xref:#żółć[the defined\nterm].");
        assertEquals(List.of(), new XrefTargets().findings(control));
        assertEquals(List.of(), new AnchorReferenceText().findings(control));
        ParsedDocument changed = parsed(root, "[[żółć]]A defined term.\n\nSee xref:#żółć[ \n ].");
        Finding finding = new AnchorReferenceText().findings(changed).getFirst();
        assertEquals(5, finding.span().startLine());
        assertEquals(5, finding.span().startColumn());
        assertTrue(finding.message().contains(this.phrase("whitespace-only", "samych białych znaków")));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[amount]]The amount is fixed; see xref:#amount[above].",
            ". [[amount]]The amount is fixed.\n. See xref:#amount[above].",
            ". Parent.\n.. [[amount]]The amount is fixed.\n.. See xref:#amount[poniżej].",
            "[[amount]]The amount is fixed.\n\nTemperatures above xref:#amount[the amount] are allowed.",
            "[[amount]]The amount is fixed.\n\nSee xref:#amount[the amount].",
            ". [[amount]]The amount is fixed.\n+\nSee xref:#amount[above]."
        }
    )
    void preservesParagraphSiblingAndNondirectionalUses(String prose, @TempDir Path root) {
        assertEquals(List.of(), new ReferenceLocality().findings(parsed(root, prose)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[amount]]The amount is fixed.\n\nSee xref:#amount[above].",
            ". [[amount]]The amount is fixed.\n.. See xref:#amount[below].",
            ". Parent.\n.. [[amount]]The amount is fixed.\n. See xref:#amount[powyżej].",
            "|===\n|[[amount]]The amount is fixed. |See xref:#amount[below].\n|==="
        }
    )
    void rejectsDirectionalLinksAcrossIndependentNativeScopes(String prose, @TempDir Path root) {
        List<Finding> found = new ReferenceLocality().findings(parsed(root, prose));
        assertEquals(1, found.size(), prose);
        assertTrue(found.getFirst().message().contains(this.phrase("same-parent sibling list", "tej samej liście")));
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String prose) {
        Path path = root.resolve("book.adoc");
        Files.writeString(path, "= Book\n\n" + this.nativeText(prose) + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(path), this.language).parsed();
    }

    private String nativeText(String text) {
        return this.language == Language.POLISH
            ? text.replace("See the appendix xref:#terms[] appendix.", "See xref:#terms[] załącznik.")
                .replaceAll("(xref:[^\\[]*\\[[^]]*]) section", "sekcja $1")
                .replaceAll("(xref:[^\\[]*\\[[^]]*]) appendix", "załącznik $1")
                .replace(" section", " sekcja").replace("|section", "|sekcja")
                .replace(" appendix", " załącznik") : text;
    }

    private String phrase(String english, String polish) {
        return this.language == Language.POLISH ? polish : english;
    }
}
