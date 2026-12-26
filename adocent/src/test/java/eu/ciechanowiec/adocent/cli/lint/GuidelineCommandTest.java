package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.host.ConfigurationFile;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class GuidelineCommandTest {

    private static final String ENGLISH = "README-guideline-writing.adoc";

    private static final String POLISH = "README-guideline-writing.pl.adoc";

    @ParameterizedTest
    @CsvSource({"en, " + POLISH + ", 1", "pl, " + ENGLISH + ", 2"})
    @SneakyThrows
    void lintRejectsAnExcludedGuidelineAndInitReportsItsRemoval(
        String language, String excluded, int removed, @TempDir Path root
    ) {
        CommandRun run = new CommandRun(root).initialized();
        run.withoutFragmentRules();
        run.document("draft.adoc");
        Path configuration = root.resolve(ConfigurationFile.PATH);
        Files.writeString(configuration, Files.readString(configuration) + "guidelines: [" + language + "]\n");
        Files.writeString(root.resolve(excluded), "edited\n");
        Outcome rejected = run.perform("lint", "draft.adoc");
        assertEquals(ExitCode.FAILED, rejected.code());
        assertTrue(rejected.diagnostics().contains(excluded), rejected.diagnostics());
        Outcome synchronizedFiles = run.perform("init");
        assertEquals(ExitCode.COMPLETED, synchronizedFiles.code(), synchronizedFiles.diagnostics());
        assertTrue(synchronizedFiles.output().contains(excluded), synchronizedFiles.output());
        assertTrue(synchronizedFiles.output().contains(removed + " removed"), synchronizedFiles.output());
        assertFalse(Files.exists(root.resolve(excluded)));
        Outcome lint = run.perform("lint", "draft.adoc");
        assertEquals(ExitCode.COMPLETED, lint.code(), lint.output() + lint.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[en]", "[pl]", "[en, pl]"})
    @SneakyThrows
    void guidelineSelectionDoesNotChangeDocumentLanguage(String selection, @TempDir Path root) {
        CommandRun run = new CommandRun(root).initialized();
        run.withoutFragmentRules();
        run.document("draft.adoc");
        run.document("draft.pl.adoc", "= Dokument\n");
        Path configuration = root.resolve(ConfigurationFile.PATH);
        Files.writeString(configuration, Files.readString(configuration) + "guidelines: " + selection + "\n");
        assertEquals(ExitCode.COMPLETED, run.perform("init").code());
        Outcome english = run.perform("lint", "draft.adoc", "--json");
        Outcome polish = run.perform("lint", "draft.pl.adoc", "--json");
        assertEquals(ExitCode.COMPLETED, english.code(), english.diagnostics());
        assertEquals(ExitCode.COMPLETED, polish.code(), polish.diagnostics());
        assertEquals("en", JsonMapper.shared().readTree(english.output()).get("language").asString());
        assertEquals("pl", JsonMapper.shared().readTree(polish.output()).get("language").asString());
    }

    @Test
    @SneakyThrows
    void setupReportsARemovalBeforeTheInitialCommit(@TempDir Path root) {
        Files.writeString(root.resolve(POLISH), "edited\n");
        Outcome setup = new CommandRun(root).perform("init");
        assertEquals(ExitCode.COMPLETED, setup.code(), setup.diagnostics());
        assertTrue(setup.output().contains(POLISH + " removed"), setup.output());
        assertTrue(setup.output().contains("1 removed"), setup.output());
        assertFalse(Files.exists(root.resolve(POLISH)));
    }
}
