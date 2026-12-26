package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
class ReferenceReviewRegressionTest {

    private static final int SECOND_LIST_POSITION = 14;

    private static final String TARGETS
        = "\n\n[[dates]]\n== Payment Dates\n\n[[fees]]\n== Fees\n\n[[terms]]\n== Terms\n";

    private final Language language;

    ReferenceReviewRegressionTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void preservesExpandedOccurrenceOwnershipForRepeatedContinuations(@TempDir Path root) {
        Files.writeString(root.resolve("reference.adoc"), "See xref:#amount[above].\n");
        ParsedDocument document = parsed(
            root, """
                [[first]]
                == First

                . [[amount]]The amount is fixed.
                +
                include::reference.adoc[]
                . Another item follows.

                [[second]]
                == Second

                . Another list begins.
                +
                include::reference.adoc[]
                . The list ends.
                """
        );
        ReferenceParagraphs contexts = new ReferenceParagraphs(document);
        assertEquals(
            List.of(6, SECOND_LIST_POSITION), contexts.all().stream()
                .filter(paragraph -> paragraph.fragment().span().path().equals(Path.of("reference.adoc")))
                .map(paragraph -> contexts.group(paragraph).orElseThrow().position()).toList()
        );
        List<Finding> findings = new ReferenceLocality().findings(document);
        assertEquals(1, findings.size());
        assertEquals(Path.of("reference.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(5, findings.getFirst().span().startColumn());
    }

    @Test
    @SneakyThrows
    void excludesOnlyTheSelfOccurrenceWhenAReferenceIsIncludedTwice(@TempDir Path root) {
        Files.writeString(root.resolve("reference.adoc"), "See xref:#first[].\n");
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
        assertEquals(1, new SelfReference().findings(document).size());
        List<Finding> findings = new SectionReferenceQualifier().findings(document);
        assertEquals(1, findings.size());
        assertEquals(Path.of("reference.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(5, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"|===\n|xref:#missing[one |two]\n|===", ". xref:#missing[one\n. two]"})
    void rejectsFabricatedReferencesAcrossNativeCellsAndItems(String source, @TempDir Path root) {
        ParsedDocument document = parsed(root, source);
        assertEquals(List.of(), document.document().markup().references());
        assertEquals(List.of(), new XrefTargets().findings(document));
        assertEquals(List.of(), new AnchorReferenceText().findings(document));
        assertEquals(List.of(), new SelfReference().findings(document));
        assertEquals(List.of(), new ExplicitAnchors().findings(document));
    }

    @Test
    @SneakyThrows
    void distinguishesAnIncludedFileNamedAsAnIndependentTarget(@TempDir Path root) {
        Path part = root.resolve("part.adoc");
        Files.writeString(part, "[[target]]\n== Target\n\nSee xref:part.adoc#target[the target].\n");
        ParsedDocument document = parsed(root, "include::part.adoc[]");
        assertEquals(1, document.facts().structure().references().documents().size());
        assertEquals(List.of(), new SelfReference().findings(document));
        Files.writeString(part, "[[target]]\n== Target\n\nSee xref:#target[the target].\n");
        assertEquals(1, new SelfReference().findings(parsed(root, "include::part.adoc[]")).size());
    }

    @Test
    void keepsWrappedReferencesWithinTheirNativeItem(@TempDir Path root) {
        ParsedDocument document = parsed(root, ". See xref:#missing[one\ncontinued].");
        assertEquals(1, document.document().markup().references().size());
        Finding finding = new XrefTargets().findings(document).getFirst();
        assertEquals(3, finding.span().startLine());
        assertEquals(7, finding.span().startColumn());
    }

    @Test
    @SneakyThrows
    void doesNotAssessATargetDocumentNamedAcrossTwoCells(@TempDir Path root) {
        Files.writeString(root.resolve("other.adoc"), "= Other\n\n[[part]]\n== Part\n");
        ParsedDocument document = parsed(root, "|===\n|xref:other.adoc#part[one |two]\n|===");
        assertEquals(List.of(), document.document().markup().references());
        assertEquals(List.of(), document.facts().structure().references().documents());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[dates,Payment Schedule]]", "[reftext=Payment Schedule]\n[[dates]]"})
    void distinguishesDisplayedLabelsFromActualSectionTitles(String declaration, @TempDir Path root) {
        String target = "\n\n" + declaration + "\n== Payment Dates\n";
        ParsedDocument concise = parsed(root, "See xref:#dates[]." + target);
        assertEquals(List.of(), new SectionReferenceQualifier().findings(concise));
        assertEquals(1, new AnchorFormat().findings(concise).size());
        List<Finding> full = new SectionReferenceQualifier().findings(
            parsed(
                root,
                "See xref:#dates[Payment Dates]." + target
            )
        );
        assertEquals(1, full.size());
        assertEquals(3, full.getFirst().span().startLine());
        assertEquals(5, full.getFirst().span().startColumn());
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    "See the section xref:#dates[Payment Dates]." + target
                )
            )
        );
    }

    @Test
    void permitsHierarchicalReferenceOnlyListsAndRejectsTheirProseMutation(@TempDir Path root) {
        String source = ". xref:#dates[]\n.. xref:#fees[]\n.. xref:#terms[]";
        assertEquals(List.of(), new SectionReferenceQualifier().findings(parsed(root, source + TARGETS)));
        assertEquals(
            2, new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    source.replace("xref:#terms[]", "The rule applies.") + TARGETS
                )
            ).size()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"POWYŻEJ", "PONIŻEJ"})
    void checksPolishCaseWhilePreservingLocalDirectionalLinks(String direction, @TempDir Path root) {
        assertEquals(
            List.of(), new ReferenceLocality().findings(
                parsed(
                    root,
                    "[[amount]]Kwota jest stała; patrz xref:#amount[" + direction + "]."
                )
            )
        );
        List<Finding> findings = new ReferenceLocality().findings(
            parsed(
                root,
                "[[amount]]Kwota jest stała.\n\nPatrz xref:#amount[" + direction + "]."
            )
        );
        assertEquals(1, findings.size());
        assertEquals(5, findings.getFirst().span().startLine());
        assertEquals(7, findings.getFirst().span().startColumn());
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String body) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Title\n\n" + this.nativeText(body) + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }

    private String nativeText(String text) {
        return this.language == Language.POLISH
            ? text.replaceAll("(xref:[^\\[]*\\[[^]]*]) section", "sekcja $1")
                .replaceAll("(xref:[^\\[]*\\[[^]]*]) appendix", "załącznik $1")
                .replace(" section", " sekcja").replace("|section", "|sekcja")
                .replace(" appendix", " załącznik") : text;
    }
}
