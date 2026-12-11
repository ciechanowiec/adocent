package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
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

    private static final String ARCHIVE = ArchivedSourceProject.ARCHIVE;

    private static final String INCLUDED = ArchivedSourceProject.INCLUDED;

    private static final String WRONG = "0".repeat(64);

    private static final String BYTES = ArchivedSourceProject.BYTES;

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesOnlyTheDigestOrPathToChangeTheDefaultVerdict(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String document = ArchivedSourceProject.document(language);
        Outcome matching = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, matching.code(), matching.output() + matching.diagnostics());
        assertEquals(0, LintAnswer.findings(matching.output()).size());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        Files.writeString(included, original.replace(ArchivedSourceProject.digest(), WRONG));
        assertFinding(
            run.perform(LINT, document, JSON), "Source.DigestMatches", ArchivedSourceProject.fieldLine(
                original, "SHA-256"
            )
        );
        Outcome plain = run.perform(LINT, document);
        assertEquals(ExitCode.ERROR_FINDINGS, plain.code());
        assertTrue(plain.output().contains("Source.DigestMatches"));
        assertTrue(plain.output().contains(INCLUDED));
        Files.writeString(included, original.replace(ARCHIVE, ".adocent/resources/sources/../../../else.txt"));
        Files.writeString(root.resolve("else.txt"), BYTES);
        assertFinding(
            run.perform(LINT, document, JSON), "Source.FileExists", ArchivedSourceProject.fieldLine(
                original, "Archived as"
            )
        );
        Files.writeString(included, original);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(matching.output(), restored.output());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void stopsBeforeDocumentChecksWhileAnArchiveHasAnIdenticalSibling(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String document = ArchivedSourceProject.document(language);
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
        CommandRun run = ArchivedSourceProject.prepared(root, "en");
        Path archive = root.resolve(ARCHIVE);
        Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(archive);
        Files.setPosixFilePermissions(archive, Set.of());
        try {
            Outcome outcome = run.perform(LINT, ArchivedSourceProject.document("en"), JSON);
            assertEquals(ExitCode.FAILED, outcome.code(), outcome.output() + outcome.diagnostics());
            assertTrue(outcome.silentOnStandardOutput());
            assertTrue(outcome.diagnostics().contains("cannot be hashed as SHA-256"));
        } finally {
            Files.setPosixFilePermissions(archive, permissions);
        }
    }

    private static void assertFinding(Outcome outcome, String rule, int line) {
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        JsonNode findings = LintAnswer.findings(outcome.output());
        assertEquals(1, findings.size(), outcome.output());
        JsonNode finding = findings.get(0);
        assertEquals(rule, finding.get("rule").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }
}
