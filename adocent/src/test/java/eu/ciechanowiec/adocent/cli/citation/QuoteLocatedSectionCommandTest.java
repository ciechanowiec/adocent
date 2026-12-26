package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.rule.source.section.HeadedDocument;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The default command rejects a section locator of an archived word-processed document or open-format
 * text naming a section that does not carry the quote, reports it at the locator in the included file
 * that wrote it, accepts the section and every section above it, and returns to the clean verdict once
 * the document is restored.
 */
class QuoteLocatedSectionCommandTest {

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    private static final String GATE = "The gate is open.";

    private static final String ROAD = "The road is closed.";

    private static final List<String> RIGHT = List.of(
        "section Scope", "section 2", "sekcja 2.1", "section retention", "Section Terms", "section 7"
    );

    @ParameterizedTest
    @CsvSource({"en,.docx", "pl,.docx", "en,.odt", "pl,.odt"})
    @SneakyThrows
    void rejectsTheWrongSectionAndAcceptsTheSectionAndItsParent(
        String language, String suffix, @TempDir Path root
    ) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String archive = ".adocent/resources/sources/terms" + suffix;
        String reported = reported(root, original, archive, bytes(suffix, GATE, ROAD));
        List.of("section Terms", "sekcja 1", "terms" + suffix + ", section Terms").forEach(
            locator -> assertEquals(
                new SourceNotation(language).said(
                    SourceLocatorMessage.SECTION_ELSEWHERE, new SourceNotation(language).locator(locator), archive,
                    new SourceNotation(language).section("\"2.1 Retention\"")
                ),
                message(QuoteLocatedPdfCommandTest.located(run, language, reported, locator), original),
                locator
            )
        );
        RIGHT.forEach(
            locator -> assertEquals(
                ExitCode.COMPLETED, QuoteLocatedPdfCommandTest.located(run, language, reported, locator).code(), locator
            )
        );
        assertEquals(
            new SourceNotation(language).said(
                SourceLocatorMessage.SECTION_NONE, new SourceNotation(language).locator("section Warranty"), archive,
                "Warranty"
            ),
            message(QuoteLocatedPdfCommandTest.located(run, language, reported, "section Warranty"), original)
        );
    }

    /*
     * The cited document is changed the way a later version of it would be, with the sentence moved
     * from the retention section to the terms, and then restored byte for byte.
     */
    @ParameterizedTest
    @CsvSource({"en,.docx", "pl,.odt"})
    @SneakyThrows
    void followsTheQuoteFromSectionToSectionAndReturnsToTheControlVerdict(
        String language, String suffix, @TempDir Path root
    ) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String control = QuoteLocatedCommandTest.lint(run, language).output();
        assertEquals(0, LintAnswer.findings(control).size(), control);
        String archive = ".adocent/resources/sources/terms" + suffix;
        byte[] document = bytes(suffix, GATE, ROAD);
        byte[] moved = bytes(suffix, ROAD, GATE);
        String reported = reported(root, original, archive, document);
        Files.write(root.resolve(archive), moved);
        String cited = reported.replace(
            new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, "section 2.1")
        );
        String digested = QuoteLocatedPdfCommandTest.digest(document);
        QuoteLocatedCommandTest.committed(
            root, included, cited.replace(digested, QuoteLocatedPdfCommandTest.digest(moved))
        );
        assertEquals(
            new SourceNotation(language).said(
                SourceLocatorMessage.SECTION_ELSEWHERE, new SourceNotation(language).locator("section 2.1"), archive,
                new SourceNotation(language).section("\"Terms\"")
            ),
            message(QuoteLocatedCommandTest.lint(run, language), original)
        );
        Files.write(root.resolve(archive), document);
        QuoteLocatedCommandTest.committed(root, included, cited);
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        QuoteLocatedCommandTest.committed(root, included, original);
        assertEquals(control, QuoteLocatedCommandTest.lint(run, language).output());
    }

    /*
     * A document with a scope numbered 2, its retention subsection numbered 2.1, and terms, the first
     * given wording standing in the retention subsection and the second in the terms.
     */
    private static byte[] bytes(String suffix, String retained, String termed) {
        HeadedDocument document = new HeadedDocument(
            List.of(
                Map.entry("h1", "1 Introduction"), Map.entry("p", "The review opens."), Map.entry("h1", "2 Scope"),
                Map.entry("h2", "2.1 Retention"), Map.entry("p", retained), Map.entry("h1", "Terms"),
                Map.entry("p", termed)
            )
        );
        return ".docx".equals(suffix) ? document.word() : document.open();
    }

    /*
     * The document written in place of the text archive and the entry naming it and its digest,
     * committed together.
     */
    @SneakyThrows
    private static String reported(Path root, String original, String archive, byte[] document) {
        Files.write(root.resolve(archive), document);
        String reported = original.replace(ARCHIVE, archive)
            .replace(QuoteLocatedPdfCommandTest.recorded(original), QuoteLocatedPdfCommandTest.digest(document));
        QuoteLocatedCommandTest.committed(root, root.resolve(INCLUDED), reported);
        return reported;
    }

    /*
     * The message of the one finding a locator gets, placed at the locator in the included entry.
     */
    private static String message(Outcome outcome, String original) {
        return QuoteLocatedCommandTest.locatedAt(outcome, original).get("message").asString();
    }
}
