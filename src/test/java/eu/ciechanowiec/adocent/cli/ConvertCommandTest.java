package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The conversion command, performed over an initialized project the way the command line performs it.
 * Every format is written by the run that was asked for it, DOCX included, and the report is drawn
 * from the files that run wrote.
 */
class ConvertCommandTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String HTML = "html";

    private static final String PDF = "pdf";

    private static final String DOCX = "docx";

    private static final List<String> WRITTEN = List.of("README.docx", "README.html", "README.pdf");

    @ParameterizedTest
    @ValueSource(strings = {HTML, PDF, DOCX})
    @SneakyThrows
    void writesTheRequestedFormatBesideTheDocument(String format, @TempDir Path workspace) {
        Outcome outcome = prepared(workspace).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, format
        );
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(Files.size(workspace.resolve("README." + format)) > 0);
    }

    /*
     * The formats are named in no order and one of them twice, and one run writes each of them once.
     */
    @Test
    void writesEveryRequestedFormatInOneRun(@TempDir Path workspace) {
        Outcome outcome = prepared(workspace).perform(everyFormat());
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(WRITTEN.stream().map(workspace::resolve).allMatch(Files::isRegularFile), outcome.output());
    }

    @Test
    void namesEveryFileTheRunWroteInTheReport(@TempDir Path workspace) {
        Outcome outcome = prepared(workspace).perform(everyFormat());
        assertTrue(WRITTEN.stream().allMatch(outcome.output()::contains), outcome.output());
        assertTrue(outcome.output().contains("3 output files"), outcome.output());
    }

    /*
     * A person watching a conversion is shown what it waits on. The line is taken back before the
     * report is written, so the report carries none of it.
     */
    @Test
    void drawsWhatTheConversionIsDoingAndTakesItBackBeforeTheReport(@TempDir Path workspace) {
        Outcome outcome = prepared(workspace).performWatched(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, HTML
        );
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("Converting README.adoc into html"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().endsWith("\r\033[2K"), outcome.diagnostics());
        assertTrue(outcome.output().contains("README.html"), outcome.output());
    }

    /*
     * The root the person is standing in is read before the document is, so a repository adocent
     * refuses is left without a file the conversion would have written.
     */
    @Test
    @SneakyThrows
    void writesNothingForARepositoryRootAdocentRefuses(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        Files.createDirectory(workspace.resolve(".vale"));
        Outcome outcome = run.perform(CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX);
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(".vale"), outcome.diagnostics());
        assertFalse(Files.exists(workspace.resolve("README.docx")));
    }

    private static CommandRun prepared(Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT);
        return run;
    }

    private static String[] everyFormat() {
        return new String[] {
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, PDF, CommandGrammar.FORMAT_OPTION, HTML,
            CommandGrammar.FORMAT_OPTION, PDF, CommandGrammar.FORMAT_OPTION, DOCX
        };
    }
}
