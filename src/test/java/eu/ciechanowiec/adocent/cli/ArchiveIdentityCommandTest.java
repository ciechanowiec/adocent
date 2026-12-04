package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default command verdicts preserve archive errors and operational read failures as separate outcomes.
 */
class ArchiveIdentityCommandTest {

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String WRONG = "0".repeat(64);

    private static final String BYTES = "The gate is open.";

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesOnlyTheDigestOrPathToChangeTheDefaultVerdict(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language);
        String document = document(language);
        Outcome matching = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, matching.code(), matching.output() + matching.diagnostics());
        assertEquals(0, LintCommandTest.findings(matching.output()).size());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        Files.writeString(included, original.replace(digest(), WRONG));
        assertFinding(run.perform(LINT, document, JSON), "Source.DigestMatches", fieldLine(original, "SHA-256"));
        Outcome plain = run.perform(LINT, document);
        assertEquals(ExitCode.ERROR_FINDINGS, plain.code());
        assertTrue(plain.output().contains("Source.DigestMatches"));
        assertTrue(plain.output().contains(INCLUDED));
        Files.writeString(included, original.replace(ARCHIVE, ".adocent/resources/sources/../../../else.txt"));
        Files.writeString(root.resolve("else.txt"), BYTES);
        assertFinding(run.perform(LINT, document, JSON), "Source.FileExists", fieldLine(original, "Archived as"));
        Files.writeString(included, original);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(matching.output(), restored.output());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void stopsBeforeDocumentChecksWhileAnArchiveHasAnIdenticalSibling(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language);
        String document = document(language);
        Outcome clean = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, clean.code(), clean.output() + clean.diagnostics());
        Path copy = root.resolve(".adocent/resources/sources/record-copy.txt");
        Files.copy(root.resolve(ARCHIVE), copy);
        Outcome stopped = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.FAILED, stopped.code(), stopped.output() + stopped.diagnostics());
        assertTrue(stopped.silentOnStandardOutput(), stopped.output());
        assertTrue(
            stopped.diagnostics().contains(
                ".adocent/resources/sources/record-copy.txt and " + ARCHIVE + " hold identical bytes"
            ),
            stopped.diagnostics()
        );
        Path nested = Files.createDirectories(copy.resolveSibling("earlier"));
        Files.move(copy, nested.resolve("record.txt"));
        Outcome moved = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, moved.code(), moved.output() + moved.diagnostics());
        assertEquals(clean.output(), moved.output());
    }

    @Test
    @SneakyThrows
    void returnsAnOperationalFailureWhenValidatedBytesCannotBeRead(@TempDir Path root) {
        CommandRun run = prepared(root, "en");
        Path archive = root.resolve(ARCHIVE);
        Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(archive);
        Files.setPosixFilePermissions(archive, Set.of());
        try {
            Outcome outcome = run.perform(LINT, document("en"), JSON);
            assertEquals(ExitCode.FAILED, outcome.code(), outcome.output() + outcome.diagnostics());
            assertTrue(outcome.silentOnStandardOutput());
            assertTrue(outcome.diagnostics().contains("cannot be hashed as SHA-256"));
        } finally {
            Files.setPosixFilePermissions(archive, permissions);
        }
    }

    private static void assertFinding(Outcome outcome, String rule, int line) {
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        JsonNode findings = LintCommandTest.findings(outcome.output());
        assertEquals(1, findings.size(), outcome.output());
        JsonNode finding = findings.get(0);
        assertEquals(rule, finding.get("rule").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }

    @SneakyThrows
    static CommandRun prepared(Path root, String language) {
        GitCommand git = new GitCommand(root);
        git.said("init", "-q");
        CommandRun run = new CommandRun(root).initialized();
        run.configured("document:\n  about: |-\n" + about(language).indent(4) + "rules: {}\n");
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\n");
        Files.writeString(root.resolve(ARCHIVE), BYTES);
        Files.createDirectories(root.resolve("bibliography"));
        Files.writeString(
            root.resolve(INCLUDED), new SourceNotation(language).fields(
                new SourceNotation(language).citation(text(language))
            )
        );
        run.document(document(language), "include::../bibliography/entry.adoc[]\n");
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the archive");
        return run;
    }

    /*
     * A test that wraps a passage over source lines to see how another rule reads across the break
     * turns off the rule that reports the break itself.
     */
    static void allowingLineBreaks(CommandRun run, String language) {
        run.configured(
            "document:\n  about: |-\n" + about(language).indent(4) + "rules:\n  Markup.ParagraphLineBreak: off\n"
        );
    }

    static String document(String language) {
        return "documents/notes.%s.adoc".formatted(language);
    }

    private static String text(String language) {
        BuiltInDefaults defaults = new BuiltInDefaults();
        String title = "pl".equals(language) ? "Notatki" : "Notes";
        String claim = "pl".equals(language) ? "Brama jest otwarta." : BYTES;
        return "= %s%n%s%n%n%s%n%n%sfootnote:gate[<<record>>, line 1: \"+%s+\".]%n%n"
            .formatted(
                title, fragment(defaults, "header") + "\n:lang: " + language, fragment(defaults, "htmlPreamble"), claim,
                BYTES
            )
            + about(language) + "\n\n[[sources]]\n== " + ("pl".equals(language) ? "Źródła" : "Sources") + "\n\n"
            + entry()
            + "\n" + fragment(defaults, "htmlFooter") + "\n";
    }

    private static String entry() {
        return """
            . [[record,Record]]_Record_
            [horizontal.source-fields]
            Title:: Record
            Type:: Report
            Archived as:: `%s`
            SHA-256:: `+%s+`
            """.formatted(ARCHIVE, digest());
    }

    private static String about(String language) {
        return "pl".equals(language)
            ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
    }

    static int fieldLine(String original, String key) {
        String english = new SourceNotation("en").field(key) + "::";
        String polish = new SourceNotation("pl").field(key) + "::";
        return original.lines().takeWhile(line -> !line.startsWith(english) && !line.startsWith(polish)).toList().size()
            + 1;
    }

    private static String fragment(BuiltInDefaults defaults, String name) {
        return defaults.fragment(name).orElseThrow();
    }

    @SneakyThrows
    private static String digest() {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(BYTES.getBytes(StandardCharsets.UTF_8))
        );
    }
}
