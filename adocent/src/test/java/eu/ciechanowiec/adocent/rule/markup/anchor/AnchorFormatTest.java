package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupAnchorMessage;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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

/**
 * Labels belong to bibliography entries at their actual source locations.
 */
@ParameterizedClass
@EnumSource(Language.class)
class AnchorFormatTest {

    private static final String SOURCES = """
        [[sources]]
        == Sources

        . [[report,Annual Report]]_Annual Report_
        [horizontal.source-fields]
        Type:: Report
        """;

    private final Language language;

    AnchorFormatTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"zrodlo-2026", "annual-report"})
    void acceptsCompleteAsciiLowercaseKebabNames(String identifier, @TempDir Path root) {
        assertEquals(List.of(), findings(root, "[[" + identifier + "]]A defined term."));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Źródło", "źródło-2026", "źródło_roczne", "annual.report:2026", "annual--report", "annual-", "2026-report"
        }
    )
    void rejectsRecognizedIdentifiersOutsideCompleteKebabSyntax(String identifier, @TempDir Path root) {
        List<Finding> findings = findings(root, "[[" + identifier + "]]A defined term.");
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"anchor:źródło[Record]", "[#źródło]"})
    void rejectsUnicodeNoncanonicalForms(String declaration, @TempDir Path root) {
        assertEquals(1, findings(root, declaration + "\nA defined term.").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[#native-target]\nA defined term.", "anchor:native-target[]A defined term."})
    @SneakyThrows
    void resolvesNativeTargetsWhileRejectingTheirNoncanonicalNotation(String declaration, @TempDir Path root) {
        Files.writeString(root.resolve("target.adoc"), declaration + "\n");
        String prose = "include::target.adoc[]\n\nSee xref:#native-target[the term].";
        ParsedDocument document = parsed(root, prose);
        assertEquals(List.of(), new XrefTargets().findings(document));
        List<Finding> notation = new AnchorFormat().findings(document);
        assertEquals(1, notation.size());
        assertEquals(Path.of("target.adoc"), notation.getFirst().span().path());
        assertEquals(1, notation.getFirst().span().startLine());
        assertEquals(1, notation.getFirst().span().startColumn());
        ParsedDocument changed = parsed(root, prose.replace("xref:#native-target", "xref:#absent-target"));
        List<Finding> unresolved = new XrefTargets().findings(changed);
        assertEquals(1, unresolved.size());
        assertEquals(Path.of("document.adoc"), unresolved.getFirst().span().path());
        assertEquals(5, unresolved.getFirst().span().startLine());
        assertEquals(5, unresolved.getFirst().span().startColumn());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupMessage.UNDECLARED_TARGET, this.language, "absent-target"),
            unresolved.getFirst().message()
        );
        assertEquals(List.of(), new XrefTargets().findings(parsed(root, prose)));
    }

    @Test
    void resolvesWholeUnicodeAndPunctuatedTargetsWithoutReadingOtherDocumentNames(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, """
                [[źródło-2026]]A term.

                [[annual.report:2026]]A record.

                xref:#źródło-2026[the term]. xref:źródło-2026[the term].
                xref:#annual.report:2026[the record].
                xref:manual.pdf[the manual]. xref:other.adoc[another document]."""
        );
        assertEquals(List.of(), new XrefTargets().findings(document));
        ParsedDocument changed = parsed(root, "[[źródło-2026]]A term.\n\nxref:#źródło-2026-more[another term].");
        List<Finding> findings = new XrefTargets().findings(changed);
        assertEquals(1, findings.size());
        assertEquals(5, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupMessage.UNDECLARED_TARGET, this.language, "źródło-2026-more"),
            findings.getFirst().message()
        );
    }

    @Test
    void doesNotResolveACommaEmptyCandidateThroughEitherAnchorProjection(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, SOURCES.replace("report,Annual Report", "report,")
                + "\nxref:#report[the report]."
        );
        assertEquals(List.of(), document.document().markup().bibliography());
        assertEquals(1, new XrefTargets().findings(document).size());
        assertEquals(1, new BibliographyItems(document.document().source()).all().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"quotes", "q", "attributes", "macros", "normal"})
    void reportsReferencesToQualifiedPassCatalogGhosts(String selector, @TempDir Path root) {
        ParsedDocument document = parsed(
            root, "Text pass:" + selector + "[text [[ghost,Ghost]]] [[after]]Following text.\n\n"
                + "xref:#ghost[the ghost]. xref:#after[after]."
        );
        assertEquals(List.of(), new AnchorFormat().findings(document));
        List<Finding> findings = new XrefTargets().findings(document);
        assertEquals(1, findings.size());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupMessage.UNDECLARED_TARGET, this.language, "ghost"),
            findings.getFirst().message()
        );
        assertEquals(5, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[term]]A defined term.",
            "[[section]]\n== Section",
            ". [[item]]An ordinary item.",
            "[[sources]]\n== Sources",
            SOURCES,
            "[[sources]]\n== Sources\n\n. [[report]]_Annual Report_",
            "`[[term,Term]]`",
            "+[[term,Term]]+",
            "+++[[term,Term]]+++",
            "\\[[term,Term]]",
            "\\anchor:term[Term]",
            "----\n[[term,Term]]\n----",
            "....\n[reftext=Term]\n....",
            "++++\nanchor:term[Term]\n++++",
            "// [[term,Term]]",
            "////\n[[term,Term]]\n////",
            "[role=reftext]\nBody.",
            "[role=\"example,reftext=unused\"]\nBody.",
            "[role='example,reftext=unused']\nBody.",
            "[notreftext=unused]\nBody."
        }
    )
    void acceptsCanonicalAnchorsAndLeavesLiteralMarkupAlone(String prose, @TempDir Path root) {
        assertEquals(List.of(), findings(root, prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[term,Term]]A definition.",
            "[[term,]]A definition.",
            "[[term, ]]A definition.",
            "[[topic,Topic]]\n== Topic",
            "[[sources,Sources]]\n== Sources",
            ". [[item,Item]]An ordinary item.",
            "[[sources]]\n== Sources\n\n[[ordinary,Ordinary]]A paragraph.",
            "anchor:term[Term]A definition.",
            "anchor:term[]A definition.",
            "[#topic,reftext=Label]\n== Topic",
            "[[topic]]\n[reftext=Label]\n== Topic",
            "[[topic]]\n[reftext=]\n== Topic",
            "[[topic]]\n[reftext=\"\"]\n== Topic",
            "[id=topic,reftext=Label]\n== Topic",
            "[role=example, reftext='Label']\nParagraph.",
            "[reftext=Label]\n[[topic]]\n== Topic"
        }
    )
    void rejectsLabelsOutsideBibliographyEntries(String prose, @TempDir Path root) {
        List<Finding> findings = findings(root, prose);
        String placement = WordingCatalog.carried().text(MarkupAnchorMessage.PLACEMENT, this.language);
        assertEquals(1, findings.stream().filter(finding -> !finding.message().equals(placement)).count(), prose);
    }

    @Test
    void doesNotExemptABodyAnchorSharingABibliographyIdentifier(@TempDir Path root) {
        List<Finding> findings = findings(root, ". [[report,Body Definition]]A definition.\n\n" + SOURCES);
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(3, findings.getFirst().span().startColumn());
    }

    @Test
    void doesNotExemptAnotherAnchorOnTheBibliographyItemLine(@TempDir Path root) {
        String written = SOURCES.replace("_Annual Report_", "_Annual Report_ [[other,Other Label]]");
        assertEquals(1, findings(root, written).size());
    }

    @Test
    @SneakyThrows
    void distinguishesIncludedBodyAndBibliographyLocations(@TempDir Path root) {
        Files.writeString(root.resolve("definition.adoc"), ". [[report,Body Definition]]A definition.\n");
        Files.writeString(root.resolve("sources.adoc"), SOURCES);
        List<Finding> findings = findings(root, "include::definition.adoc[]\n\ninclude::sources.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("definition.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(3, findings.getFirst().span().startColumn());
    }

    @Test
    @SneakyThrows
    void reportsIncludedReferenceAttributesAtTheirOriginalLocation(@TempDir Path root) {
        Files.writeString(root.resolve("section.adoc"), "[[topic]]\n[reftext=Label]\n== Topic\n");
        List<Finding> findings = findings(root, "include::section.adoc[]");
        assertEquals(2, findings.size());
        assertEquals(Path.of("section.adoc"), findings.getFirst().span().path());
        assertEquals(2, findings.getFirst().span().startLine());
        assertEquals(2, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"", "'"})
    void masksAQuotedValueOfAnyLength(String quote, @TempDir Path root) {
        String role = "[role=" + quote + "retained ".repeat(12_000) + "\\" + quote + ",reftext=unused" + quote;
        assertEquals(List.of(), findings(root, role + "]\nBody."));
        assertEquals(1, findings(root, role + ",reftext=Label]\nBody.").size());
    }

    private List<Finding> findings(Path root, String prose) {
        return new AnchorFormat().findings(parsed(root, prose));
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String prose) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Anchor Example\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
