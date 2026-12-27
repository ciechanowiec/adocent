package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * The default command rejects a line locator that names lines not carrying a quote the archived text
 * file carries elsewhere, reports it at the locator in the included file that wrote it, and returns
 * to the clean verdict once the locator is repaired.
 */
class QuoteLocatedCommandTest {

    private static final char BYTE_ORDER_MARK = 0xFEFF;

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Source.QuoteLocated";

    private static final String BYTES = "The gate is open.";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    /*
     * A byte order mark, line endings of a carriage return and a line feed, and no ending after the
     * last line, so the quote stands on line 2 whichever of those a count gets wrong.
     */
    /*
     * Written with line feeds alone. The guarded .gitattributes has Git store every archived text
     * file with line feeds, so an archive written with carriage returns would be committed as other bytes
     * than the file holds, and Source.GitPinned would read it as never pinned.
     */
    private static final String TEXT = BYTE_ORDER_MARK + "The road is closed.\nThe gate is open.";

    private static final List<String> WRONG = List.of("line 1", "wiersz 1", "record.txt, lines 1-1");

    private static final List<String> RIGHT = List.of(
        "line 2", "wiersz 2", "lines 1-2", "record.txt, line 2", ARCHIVE + ", wiersze 2-2"
    );

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void rejectsTheWrongLineAndAcceptsTheLineTheQuoteStandsOn(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String control = lint(run, language).output();
        assertEquals(0, LintAnswer.findings(control).size(), control);
        Files.writeString(root.resolve(ARCHIVE), TEXT);
        String moved = original.replace(digest(BYTES), digest(TEXT));
        committed(root, included, moved);
        SourceNotation notation = new SourceNotation(language);
        for (String locator : Stream.concat(WRONG.stream(), RIGHT.stream()).toList()) {
            Files.writeString(
                included, moved.replace(
                    notation.citation(ITEM), notation.item(ITEM, locator)
                )
            );
            Outcome outcome = lint(run, language);
            if (WRONG.contains(locator)) {
                assertElsewhere(outcome, original, notation, locator);
            } else {
                assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
            }
        }
        Files.writeString(
            included, moved.replace(
                notation.citation(ITEM), notation.item(ITEM, "line 3")
            )
        );
        JsonNode beyond = single(lint(run, language));
        assertEquals(
            notation.said(SourceLocatorMessage.LINES_BEYOND, notation.locator("line 3"), ARCHIVE, 2),
            beyond.get("message").asString()
        );
        Files.writeString(root.resolve(ARCHIVE), BYTES);
        committed(root, included, original);
        assertEquals(control, lint(run, language).output());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void leavesAQuoteMissingFromTheFileToTheRuleAboutTheQuote(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        Files.writeString(
            included, original.replace(
                new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(
                    ITEM.replace("open.", "shut."), "line 9"
                )
            )
        );
        JsonNode finding = single(lint(run, language));
        assertEquals("Source.QuoteFound", finding.get("rule").asString());
    }

    private static void assertElsewhere(
        Outcome outcome, String original, SourceNotation notation, String locator
    ) {
        assertEquals(
            notation.said(
                SourceLocatorMessage.LINES_ELSEWHERE, notation.locator(locator), ARCHIVE, notation.locator("line 2")
            ),
            locatedAt(outcome, original).get("message").asString()
        );
    }

    /*
     * The one finding of a run, asserted to be an error of this rule placed at the locator the
     * template's citation writes in the included file.
     */
    static JsonNode locatedAt(Outcome outcome, String original) {
        JsonNode finding = single(outcome);
        assertEquals(RULE, finding.get("rule").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        String claim = original.lines().filter(line -> line.contains("footnote:gate[")).findFirst().orElseThrow();
        long number = original.lines().takeWhile(text -> !text.contains("footnote:gate[")).count() + 1;
        assertEquals(number, finding.get("line").asLong());
        assertEquals(claim.indexOf(">>, ") + ">>, ".length() + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        return finding;
    }

    static JsonNode single(Outcome outcome) {
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        List<JsonNode> findings = LintAnswer.findings(outcome.output()).valueStream()
            .toList();
        assertEquals(1, findings.size(), outcome.output());
        return findings.getFirst();
    }

    static Outcome lint(CommandRun run, String language) {
        return run.perform("lint", ArchivedSourceProject.document(language), "--json");
    }

    /*
     * The archive and its entry change together and are committed together, so the verdict turns on
     * the locator alone and not on an archive the repository has not pinned yet.
     */
    @SneakyThrows
    static void committed(Path root, Path included, String text) {
        Files.writeString(included, text);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the archive");
    }

    @SneakyThrows
    private static String digest(String text) {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))
        );
    }
}
