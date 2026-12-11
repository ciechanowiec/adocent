package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VocabularyCommandTest {

    private static final String VOCABULARY = ".adocent/vocabulary.txt";

    private static final String DOCUMENT = "README.adoc";

    private static final String UNREADABLE_INCLUDE = "included.adoc";

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @SneakyThrows
    void stopsLintAndExplainsHowToRestoreTheMissingVocabulary(boolean json, @TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        Files.delete(workspace.resolve(VOCABULARY));
        Outcome outcome = json
            ? run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION)
            : run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains(VOCABULARY), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("is missing"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("Restore it from version control"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("run 'adocent init' to create an empty file"), outcome.diagnostics());
        assertFalse(Files.exists(workspace.resolve(VOCABULARY)));
    }

    @Test
    @SneakyThrows
    void refusesTheMissingVocabularyBeforeReadingDocumentIncludes(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(DOCUMENT, "= Title%n%ninclude::%s[]%n".formatted(UNREADABLE_INCLUDE));
        Files.writeString(workspace.resolve(UNREADABLE_INCLUDE), "Text", StandardCharsets.UTF_16);
        Files.delete(workspace.resolve(VOCABULARY));
        Outcome missingVocabulary = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.FAILED, missingVocabulary.code());
        assertTrue(missingVocabulary.silentOnStandardOutput());
        assertTrue(missingVocabulary.diagnostics().contains(VOCABULARY), missingVocabulary.diagnostics());
        assertFalse(missingVocabulary.diagnostics().contains(UNREADABLE_INCLUDE), missingVocabulary.diagnostics());
        Files.createFile(workspace.resolve(VOCABULARY));
        Outcome unreadableInclude = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.FAILED, unreadableInclude.code());
        assertTrue(unreadableInclude.diagnostics().contains(UNREADABLE_INCLUDE), unreadableInclude.diagnostics());
        assertTrue(unreadableInclude.diagnostics().contains("is not UTF-8 text"), unreadableInclude.diagnostics());
    }

    @Test
    @SneakyThrows
    void resumesLintAfterInitRecreatesTheMissingVocabularyAsAnEmptyFile(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(DOCUMENT, "= Title\n\nThe client asked for a report.\n");
        Path vocabulary = workspace.resolve(VOCABULARY);
        Files.delete(vocabulary);
        assertEquals(ExitCode.FAILED, run.perform("lint", DOCUMENT).code());
        assertEquals(ExitCode.COMPLETED, run.perform("init").code());
        assertEquals("", Files.readString(vocabulary));
        Outcome linted = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.COMPLETED, linted.code());
        assertEquals(0, LintAnswer.parsed(linted).size());
        assertTrue(linted.diagnostics().isEmpty(), linted.diagnostics());
    }
}
