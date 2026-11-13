package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.NativeFacts;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.wording.ExpansionSections;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class AcronymOrderTest {

    private static final int SECOND_USE_LINE = 17;

    private static final Vocabulary NONE = new Vocabulary(Set.of());

    private final Language language;

    AcronymOrderTest(Language language) {
        this.language = language;
    }

    @Test
    void reportsOnlyTheUseBeforeAnExpansionOnTheSameLine(@TempDir Path root) {
        List<Finding> raised = raised(root, "GNI rose. The gross national income (GNI) rose. GNI rose.");
        assertEquals(List.of(1), raised.stream().map(finding -> finding.span().startColumn()).toList());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"gross national\nincome (GNI). GNI rose.",
            "gross national income\n(GNI). GNI rose.", "Gross National\nIncome (GNI). GNI rose.",
            "civil society organizations (CSOs). CSOs met.", "żółty znak wodny (ŻZW). ŻZW działa.",
            "_gross national\nincome (GNI)_. GNI rose.", "__gross national\nincome (GNI)__. GNI rose."}
    )
    void acceptsWrappedAndPluralIntroductions(String prose, @TempDir Path root) {
        assertEquals(List.of(), raised(root, prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"gross national\n\nincome (GNI).", "* gross national\n* income (GNI).",
            "|===\n|gross national |income (GNI)\n|===", "gross national\n\n=== income (GNI)",
            "_gross national\n\nincome (GNI)_", "* _gross national\n* income (GNI)_",
            "|===\n|_gross national |income (GNI)_\n|==="}
    )
    void doesNotBorrowWordsFromAnotherNativeOwner(String prose, @TempDir Path root) {
        assertEquals(
            List.of(
                "'%s' is used before the document expands it; write its full name followed by '(%s)'".formatted(
                    this.acronym(), this.acronym()
                )
            ),
            raised(root, prose).stream().map(Finding::message).toList()
        );
    }

    @Test
    void resetsAtTopLevelSectionsButNotSubsections(@TempDir Path root) {
        String prose = """
            gross national income (GNI).

            == First

            GNI rose.

            gross national income (GNI).

            === Detail

            GNI rose.

            == Second

            GNI fell.""";
        assertEquals(
            List.of(7, SECOND_USE_LINE), raised(root, prose).stream().map(finding -> finding.span().startLine())
                .toList()
        );
    }

    @Test
    void resetsBeforeTheTopLevelHeadingWording(@TempDir Path root) {
        assertEquals(
            List.of(5), raised(root, "gross national income (GNI).\n\n== GNI Growth")
                .stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @Test
    void resetsAfterAnItalicizedExpansion(@TempDir Path root) {
        assertEquals(
            List.of(7), raised(root, "_gross national income (GNI)_.\n\n== Growth\n\nGNI rose.")
                .stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @Test
    @SneakyThrows
    void keepsItalicizedExpansionOffsetsAcrossAnInclude(@TempDir Path root) {
        Files.writeString(root.resolve("words.adoc"), this.nativeText("income (GNI)_. GNI rose.\n"));
        assertEquals(List.of(), raised(root, "_gross national\ninclude::words.adoc[]"));
        Files.writeString(
            root.resolve("words.adoc"), this.nativeText("income (GNI)_. GNI rose.\n\n== Growth\n\nGNI fell.\n")
        );
        List<Finding> findings = raised(root, "_gross national\ninclude::words.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("words.adoc"), findings.getFirst().span().path());
        assertEquals(5, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
    }

    @Test
    void leavesDisplayedHeadingAndLowerSectionOutsideTheReset(@TempDir Path root) {
        assertEquals(
            List.of(), raised(
                root, """
                    == First

                    gross national income (GNI).

                    ----
                    == Displayed
                    ----

                    === Details

                    GNI rose."""
            )
        );
    }

    @Test
    @SneakyThrows
    void usesTheNativeDepthAfterAnExplicitLevelOffset(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), this.nativeText("== Nested\n\nGNI rose.\n"));
        assertEquals(
            List.of(), raised(
                root, """
                    == First

                    gross national income (GNI).

                    :leveloffset: +1

                    include::part.adoc[]

                    :leveloffset: -1"""
            )
        );
    }

    @Test
    @SneakyThrows
    void keepsRepeatedIncludeOccurrencesSeparate(@TempDir Path root) {
        Files.writeString(
            root.resolve("part.adoc"), this.nativeText("== Part\n\nGNI rose.\n\ngross national income (GNI).\n")
        );
        Path included = Path.of("part.adoc");
        List<Finding> raised = raised(root, "include::part.adoc[]\n\ninclude::part.adoc[]");
        assertEquals(
            List.of(included, included),
            raised.stream().map(finding -> finding.span().path()).toList()
        );
        assertEquals(List.of(3, 3), raised.stream().map(finding -> finding.span().startLine()).toList());
    }

    @Test
    @SneakyThrows
    void mapsAnExpansionAcrossAnIncludeAndReportsItsEarlierUse(@TempDir Path root) {
        Files.writeString(root.resolve("words.adoc"), this.nativeText("income (GNI). GNI rose.\n"));
        assertEquals(
            List.of(3), raised(root, "GNI rose. gross national\ninclude::words.adoc[]")
                .stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @Test
    void preservesFamiliarTermsNamesQuotesAndCode(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, """
                DNA, UTC and PDF. PDFs. APIs. `GNI`.

                [quote]
                ____
                GNI rose.
                ____

                The GNI Institute opened."""
        );
        assertEquals(
            List.of(), new Acronyms(new Vocabulary(Set.of(this.nativeText("GNI Institute")))).findings(document)
        );
    }

    @Test
    void stillReportsUnintroducedPluralForms(@TempDir Path root) {
        assertEquals(
            List.of(
                this.nativeText(
                    "'CSOs' is used before the document expands it; write its full name followed by '(CSOs)'"
                )
            ),
            raised(root, "The CSOs met.").stream().map(Finding::message).toList()
        );
    }

    @Test
    void recognizesTheUnicodeUppercaseCandidate(@TempDir Path root) {
        assertEquals(
            List.of("'ŻZW' is used before the document expands it; write its full name followed by '(ŻZW)'"),
            raised(root, "ŻZW działa.").stream().map(Finding::message).toList()
        );
    }

    @Test
    void retainsTheCapitalizedPairWithinItsOwnParagraph(@TempDir Path root) {
        assertEquals(List.of(), raised(root, "Introduction\n\nExpanded Form (XYZ). XYZ rose."));
    }

    @Test
    void placesNoSectionBoundaryWhenTheNativeHeadingsDoNotCoverEverySection(@TempDir Path root) {
        ParsedDocument parsed = parsed(root, "== First\n\nGNI rose.\n\n== Second\n\nGNI fell.");
        NativeFacts facts = parsed.facts();
        ParsedDocument uncovered = new ParsedDocument(
            parsed.document(), new NativeFacts(facts.sourceRecords(), List.of(), facts.blocks(), facts.structure())
        );
        assertEquals(2, new ExpansionSections(parsed).offsets().size());
        assertEquals(List.of(), new ExpansionSections(uncovered).offsets());
    }

    private List<Finding> raised(Path root, String prose) {
        return new Acronyms(NONE).findings(parsed(root, prose));
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String prose) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, this.nativeText("= Notes\n\n" + prose + "\n"));
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }

    private String acronym() {
        return this.language == Language.ENGLISH ? "GNI" : "DNB";
    }

    private String nativeText(String text) {
        return this.language == Language.ENGLISH ? text : text
            .replace("gross national", "dochód narodowy").replace("Gross National", "Dochód Narodowy")
            .replace("income", "brutto").replace("Income", "Brutto").replace("GNI", "DNB")
            .replace("civil society organizations", "organizacje społeczeństwa obywatelskiego")
            .replace("CSOs", "OSO").replace("GNI Institute", "Instytut DNB");
    }
}
