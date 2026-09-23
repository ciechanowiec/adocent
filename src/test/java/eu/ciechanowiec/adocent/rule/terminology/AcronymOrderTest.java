package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentReading;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AcronymOrderTest {

    private static final int SECOND_USE_LINE = 17;

    private static final Vocabulary NONE = new Vocabulary(Set.of());

    @Test
    void reportsOnlyTheUseBeforeAnExpansionOnTheSameLine(@TempDir Path root) {
        List<Finding> raised = raised(root, "GNI rose. The gross national income (GNI) rose. GNI rose.");
        assertEquals(List.of(1), raised.stream().map(finding -> finding.span().startColumn()).toList());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"gross national\nincome (GNI). GNI rose.",
            "gross national income\n(GNI). GNI rose.", "Gross National\nIncome (GNI). GNI rose.",
            "civil society organizations (CSOs). CSOs met.", "żółty znak wodny (ŻZW). ŻZW działa."}
    )
    void acceptsWrappedAndPluralIntroductions(String prose, @TempDir Path root) {
        assertEquals(List.of(), raised(root, prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"gross national\n\nincome (GNI).", "* gross national\n* income (GNI).",
            "|===\n|gross national |income (GNI)\n|===", "gross national\n\n=== income (GNI)"}
    )
    void doesNotBorrowWordsFromAnotherNativeOwner(String prose, @TempDir Path root) {
        assertEquals(
            List.of("'GNI' is used before the document expands it"),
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
        Files.writeString(root.resolve("part.adoc"), "== Nested\n\nGNI rose.\n");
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
        Files.writeString(root.resolve("part.adoc"), "== Part\n\nGNI rose.\n\ngross national income (GNI).\n");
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
        Files.writeString(root.resolve("words.adoc"), "income (GNI). GNI rose.\n");
        assertEquals(
            List.of(3), raised(root, "GNI rose. gross national\ninclude::words.adoc[]")
                .stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @Test
    void preservesFamiliarTermsNamesQuotesAndCode(@TempDir Path root) {
        Document document = parsed(
            root, """
                DNA, GDP and PDF. PDFs. APIs. `GNI`.

                [quote]
                ____
                GNI rose.
                ____

                The GNI Institute opened."""
        );
        assertEquals(List.of(), new Acronyms(new Vocabulary(Set.of("GNI Institute"))).findings(document));
    }

    @Test
    void stillReportsUnintroducedPluralForms(@TempDir Path root) {
        assertEquals(
            List.of("'CSOs' is used before the document expands it"),
            raised(root, "The CSOs met.").stream().map(Finding::message).toList()
        );
    }

    @Test
    void recognizesTheUnicodeUppercaseCandidate(@TempDir Path root) {
        assertEquals(
            List.of("'ŻZW' is used before the document expands it"),
            raised(root, "ŻZW działa.").stream().map(Finding::message).toList()
        );
    }

    @Test
    void retainsTheCapitalizedPairWithinItsOwnParagraph(@TempDir Path root) {
        assertEquals(List.of(), raised(root, "Introduction\n\nExpanded Form (XYZ). XYZ rose."));
    }

    @Test
    void preservesOrderingForALegacyModelWithoutNativeHeadingFacts(@TempDir Path root) {
        Document parsed = parsed(root, "== First\n\nGNI rose. gross national income (GNI) rose.");
        Document legacy = new Document(
            parsed.language(), parsed.input(), new DocumentReading(
                parsed.reading().attributes(), parsed.reading().includedFiles(), parsed.reading().diagnostics()
            ), parsed.body(), parsed.markup(), parsed.source(), parsed.span()
        );
        assertEquals(
            List.of(1), new Acronyms(NONE).findings(legacy).stream()
                .map(finding -> finding.span().startColumn()).toList()
        );
    }

    private static List<Finding> raised(Path root, String prose) {
        return new Acronyms(NONE).findings(parsed(root, prose));
    }

    @SneakyThrows
    private static Document parsed(Path root, String prose) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
    }
}
