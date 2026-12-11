package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Status-clean CRLF archives fail with a repair in both draft and committed documents.
 */
class LineEndingsCommandTest {

    private static final String RULE = "Source.LineEndings";

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String TEXT = ".adocent/resources/sources/record.txt";

    private static final String MAIL = ".adocent/resources/sources/2026-09-22-1405-record.eml";

    private static final String CONTENT = "The gate is open.\r\n";

    private static final String MESSAGE = "From: Registrar <registrar@example.com>\r\n"
        + "Date: Tue, 22 Sep 2026 14:05:31 +0200\r\nSubject: Record\r\n\r\n" + CONTENT;

    @ParameterizedTest
    @CsvSource(
        {
            "en,false,false", "en,false,true", "en,true,false", "en,true,true",
            "pl,false,false", "pl,false,true", "pl,true,false", "pl,true,true"
        }
    )
    @SneakyThrows
    void rejectsNormalizedArchivesEvenWhenGitStatusIsClean(
        String language, boolean draft, boolean email, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language, email);
        assertEquals("", status(root));
        String archiveName = email ? MAIL : TEXT;
        Path archive = root.resolve(archiveName);
        String entry = Files.readString(root.resolve(INCLUDED));
        if (draft) {
            String title = "pl".equals(language) ? "Notatki archiwalne" : "Archive Notes";
            Files.writeString(root.resolve(INCLUDED), entry.replaceFirst("= [^\n]*", "= " + title));
        }
        byte[] original = Files.readAllBytes(archive);
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(language), "--json");
        assertArrayEquals(original, Files.readAllBytes(archive));
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        JsonNode finding = only(outcome);
        assertEquals(RULE, finding.get("rule").asString());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(ArchivedSourceProject.fieldLine(entry, "Archived as"), finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals(
            new SourceNotation(language).said(SourceMessage.LINE_ENDINGS, archiveName),
            finding.get("message").asString()
        );
    }

    @Test
    @SneakyThrows
    void clearsTheErrorOnlyAfterConvertingTheBytesAndUpdatingTheDigest(@TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, true);
        Path archive = root.resolve(MAIL);
        Files.writeString(archive, MESSAGE.replace("\r\n", "\n"));
        Outcome stale = run.perform("lint", ArchivedSourceProject.document(ENGLISH), "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, stale.code());
        assertEquals("Source.DigestMatches", only(stale).get("rule").asString());
        updateDigest(root, archive);
        Outcome repaired = run.perform("lint", ArchivedSourceProject.document(ENGLISH), "--json");
        assertEquals(ExitCode.COMPLETED, repaired.code(), repaired.output() + repaired.diagnostics());
        assertEquals(0, LintAnswer.findings(repaired.output()).size());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @SneakyThrows
    void respectsItsOwnConfigurationAndSuppression(boolean suppression, @TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, false);
        if (suppression) {
            Path entry = root.resolve(INCLUDED);
            Files.writeString(
                entry, Files.readString(entry).replace(
                    "Archived as::", "// adocent-disable-next-line " + RULE + "\nArchived as::"
                )
            );
        } else {
            configure(root, "  " + RULE + ": off\n");
        }
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH), "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals(0, LintAnswer.findings(outcome.output()).size());
    }

    @Test
    void runsWhenBothGenericPinningRulesAreOff(@TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, false);
        configure(root, "  Source.GitPinned: off\n  Source.GitPinnedDraft: off\n");
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH), "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(RULE, only(outcome).get("rule").asString());
    }

    @Test
    void retainsIndependentStagedChanges(@TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, false);
        new GitCommand(root).said("update-index", "--chmod=+x", "--", TEXT);
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH), "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(
            List.of("Source.GitPinned", RULE), LintAnswer.findings(outcome.output()).valueStream()
                .map(finding -> finding.get("rule").asString()).sorted().toList()
        );
    }

    private static JsonNode only(Outcome outcome) {
        JsonNode findings = LintAnswer.findings(outcome.output());
        assertEquals(1, findings.size(), outcome.output() + outcome.diagnostics());
        return findings.get(0);
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String language, boolean email) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path archive = run.workingDirectory().resolve(email ? MAIL : TEXT);
        Files.writeString(archive, email ? MESSAGE : CONTENT);
        if (email) {
            Path entry = root.resolve(INCLUDED);
            SourceNotation notation = new SourceNotation(language);
            Files.writeString(
                entry, Files.readString(entry).replace(TEXT, MAIL)
                    .replace(notation.locator("line 1"), notation.locator("page 1"))
            );
        }
        updateDigest(root, archive);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record normalized archive text");
        return run;
    }

    @SneakyThrows
    private static void updateDigest(Path root, Path archive) {
        String digest = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(archive))
        );
        Path entry = root.resolve(INCLUDED);
        Files.writeString(entry, Files.readString(entry).replaceFirst("SHA-256::.*", "SHA-256:: `+" + digest + "+`"));
    }

    @SneakyThrows
    private static void configure(Path root, String settings) {
        Path configuration = root.resolve(".adocent/adocent.yaml");
        Files.writeString(configuration, Files.readString(configuration).replace("rules: {}", "rules:\n" + settings));
    }

    @SneakyThrows
    private static String status(Path root) {
        Process process = new ProcessBuilder("git", "-C", root.toString(), "status", "--porcelain").start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor());
        return output;
    }
}
