package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.rule.source.pdf.PagedPdf;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The default command rejects a page locator of an archived report naming a page that neither counts
 * nor prints the page the quote stands on, reports it at the locator in the included file that wrote
 * it, accepts the counted and the printed page alike, and returns to the clean verdict once the locator
 * is repaired or the report is restored.
 */
class QuoteLocatedPdfCommandTest {

    private static final int PAGES = 4;

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String REPORT = ".adocent/resources/sources/gates.pdf";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    private static final String GATE = "The gate is open.";

    private static final String ROAD = "The road is closed.";

    private static final List<String> WRONG = List.of("page 2", "strona 4", "gates.pdf, page 2");

    private static final List<String> RIGHT = List.of(
        "page 3", "page 1", "strona 3", "strony 1-2", REPORT + ", page 1", "p. 2", "page ii"
    );

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void rejectsTheWrongPageAndAcceptsTheCountedAndThePrintedPage(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String reported = reported(root, original, report(GATE, ROAD));
        WRONG.forEach(
            locator -> assertEquals(
                new SourceNotation(language).said(
                    SourceLocatorMessage.PAGES_ELSEWHERE, new SourceNotation(language).locator(locator), REPORT,
                    new SourceNotation(language).locator("page 3")
                ),
                QuoteLocatedCommandTest.locatedAt(located(run, language, reported, locator), original).get("message")
                    .asString()
            )
        );
        RIGHT.forEach(
            locator -> assertEquals(ExitCode.COMPLETED, located(run, language, reported, locator).code(), locator)
        );
        assertEquals(
            new SourceNotation(language).said(
                SourceLocatorMessage.PAGES_BEYOND, new SourceNotation(language).locator("page 9"), REPORT, PAGES
            ) + new SourceNotation(language).said(SourceLocatorMessage.PAGES_UNPRINTED),
            QuoteLocatedCommandTest.locatedAt(located(run, language, reported, "page 9"), original).get("message")
                .asString()
        );
    }

    /*
     * The cited report is changed the way a later edition of it would be, with the sentence moved from
     * the page printing 1 to the page printing 2, and then restored byte for byte.
     */
    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void followsTheQuoteFromPageToPageAndReturnsToTheControlVerdict(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String control = QuoteLocatedCommandTest.lint(run, language).output();
        assertEquals(0, LintAnswer.findings(control).size(), control);
        byte[] report = report(GATE, ROAD);
        byte[] moved = report(ROAD, GATE);
        String reported = reported(root, original, report);
        Files.write(root.resolve(REPORT), moved);
        String cited = reported.replace(
            new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, "page 1")
        );
        QuoteLocatedCommandTest.committed(root, included, cited.replace(digest(report), digest(moved)));
        assertEquals(
            new SourceNotation(language).said(
                SourceLocatorMessage.PAGES_ELSEWHERE, new SourceNotation(language).locator("page 1"), REPORT,
                new SourceNotation(language).locator("page 4")
            ),
            QuoteLocatedCommandTest.locatedAt(QuoteLocatedCommandTest.lint(run, language), original).get("message")
                .asString()
        );
        String repaired = reported.replace(
            new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, "page 2")
        );
        QuoteLocatedCommandTest.committed(root, included, repaired.replace(digest(report), digest(moved)));
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        Files.write(root.resolve(REPORT), report);
        QuoteLocatedCommandTest.committed(root, included, cited);
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        QuoteLocatedCommandTest.committed(root, included, original);
        assertEquals(control, QuoteLocatedCommandTest.lint(run, language).output());
    }

    /*
     * A report numbering its two pages of front matter i and ii, so the page printing 1 is the third
     * page of the file.
     */
    private static byte[] report(String first, String second) {
        return new PagedPdf(
            List.of(
                List.of("Annual Report", "i"), List.of("Contents", "ii"), List.of(first, "1"), List.of(second, "2")
            ),
            true
        ).bytes();
    }

    /*
     * The report written in place of the text archive and the entry naming it and its digest, committed
     * together.
     */
    @SneakyThrows
    private static String reported(Path root, String original, byte[] report) {
        Files.write(root.resolve(REPORT), report);
        String reported = original.replace(ARCHIVE, REPORT).replace(recorded(original), digest(report));
        QuoteLocatedCommandTest.committed(root, root.resolve(INCLUDED), reported);
        return reported;
    }

    /**
     * Lints the included entry with the locator of its item replaced.
     *
     * @param run      the command run of the project
     * @param language the language of the document
     * @param reported the included entry, citing the archived file
     * @param locator  the locator to write in place of the line locator
     * @return the outcome of the run
     */
    @SneakyThrows
    static Outcome located(CommandRun run, String language, String reported, String locator) {
        Files.writeString(
            run.workingDirectory().resolve(INCLUDED), reported.replace(
                new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, locator)
            )
        );
        return QuoteLocatedCommandTest.lint(run, language);
    }

    /**
     * Reads the digest the entry records for the text archive it starts with.
     *
     * @param entry the included entry
     * @return the digest, in hexadecimal
     */
    static String recorded(String entry) {
        String recorded = entry.lines().filter(line -> line.startsWith("SHA-256::")).findFirst().orElseThrow();
        return recorded.substring(recorded.indexOf("`+") + 2, recorded.indexOf("+`"));
    }

    /**
     * Digests bytes the way an entry records them.
     *
     * @param bytes the bytes of an archived file
     * @return the SHA-256 digest, in hexadecimal
     */
    @SneakyThrows
    static String digest(byte[] bytes) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
