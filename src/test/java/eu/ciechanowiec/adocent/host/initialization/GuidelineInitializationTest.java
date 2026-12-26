package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class GuidelineInitializationTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String ENGLISH = "README-guideline-writing.adoc";

    private static final String POLISH = "README-guideline-writing.pl.adoc";

    private static final String ENGLISH_RULES = ".agents/skills/guideline-review/rules.md";

    private static final String POLISH_RULES = ".agents/skills/guideline-review/rules.pl.md";

    private static final String SKILL = ".agents/skills/guideline-review/SKILL.md";

    private static final String CODEX_POLICY = ".agents/skills/guideline-review/agents/openai.yaml";

    private static final String EDITED = "edited guideline\n";

    private static final List<String> SELECTIONS = List.of("[en]", "[pl]", "[en, pl]");

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {"[en]|true|false", "[pl]|false|true", "[en, pl]|true|true", "[pl, en]|true|true"}
    )
    void initializesOnlyTheSelectedGuidelines(String selection, boolean english, boolean polish, @TempDir Path root) {
        configured(root, selection);
        new Initialization(root, ACCOUNT).performed();
        assertEquals(english, Files.isRegularFile(root.resolve(ENGLISH)));
        assertEquals(polish, Files.isRegularFile(root.resolve(POLISH)));
        assertEquals(english, Files.isRegularFile(root.resolve(ENGLISH_RULES)));
        assertEquals(polish, Files.isRegularFile(root.resolve(POLISH_RULES)));
        assertTrue(Files.isDirectory(root.resolve(".git")));
    }

    @ParameterizedTest
    @MethodSource("transitions")
    @SneakyThrows
    void synchronizesEverySelectionTransitionAndThenChangesNothing(String before, String after, @TempDir Path root) {
        configured(root, before);
        new Initialization(root, ACCOUNT).performed();
        configured(root, after);
        String configuration = Files.readString(root.resolve(ConfigurationFile.PATH));
        new Initialization(root, ACCOUNT).performed();
        assertEquals(configuration, Files.readString(root.resolve(ConfigurationFile.PATH)));
        assertEquals(after.contains("en"), Files.isRegularFile(root.resolve(ENGLISH)));
        assertEquals(after.contains("pl"), Files.isRegularFile(root.resolve(POLISH)));
        assertEquals(after.contains("en"), Files.isRegularFile(root.resolve(ENGLISH_RULES)));
        assertEquals(after.contains("pl"), Files.isRegularFile(root.resolve(POLISH_RULES)));
        assertTrue(new InitializationResource(SKILL).matches(root.resolve(SKILL)));
        assertTrue(new InitializationResource(CODEX_POLICY).matches(root.resolve(CODEX_POLICY)));
        assertTrue(
            new Initialization(root, ACCOUNT).performed().files().stream()
                .allMatch(file -> file.change() == Synchronization.Change.UNCHANGED)
        );
    }

    private static Stream<Arguments> transitions() {
        return SELECTIONS.stream().flatMap(before -> SELECTIONS.stream().map(after -> Arguments.of(before, after)));
    }

    @ParameterizedTest
    @CsvSource({"en, " + ENGLISH + ", " + POLISH, "pl, " + POLISH + ", " + ENGLISH})
    @SneakyThrows
    void restoresSelectedAndRemovesExcludedEditedGuidelines(
        String language, String selected, String excluded,
        @TempDir Path root
    ) {
        configured(root, "[en, pl]");
        new Initialization(root, ACCOUNT).performed();
        Files.writeString(root.resolve(selected), EDITED);
        Files.writeString(root.resolve(excluded), EDITED);
        configured(root, "[" + language + "]");
        Synchronization result = new Initialization(root, ACCOUNT).performed();
        assertTrue(new InitializationResource(selected).matches(root.resolve(selected)));
        assertFalse(Files.exists(root.resolve(excluded)));
        assertTrue(
            result.files().contains(new Synchronization.File(root.resolve(excluded), Synchronization.Change.REMOVED))
        );
    }

    @Test
    @SneakyThrows
    void defaultsToEnglishWhenAnExistingConfigurationOmitsTheSetting(@TempDir Path root) {
        configured(root, "[en, pl]");
        new Initialization(root, ACCOUNT).performed();
        Files.writeString(root.resolve(ConfigurationFile.PATH), "version: previous\n");
        new Initialization(root, ACCOUNT).performed();
        assertTrue(new InitializationResource(ENGLISH).matches(root.resolve(ENGLISH)));
        assertFalse(Files.exists(root.resolve(POLISH)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[en, en]", "[pl, pl]", "[de]", "[en, pl, de]", "null", "en", "en+pl", "{}", "[1]"})
    @SneakyThrows
    void rejectsInvalidSelectionsBeforeCreatingGitOrChangingFiles(String selection, @TempDir Path root) {
        configured(root, selection);
        Files.writeString(root.resolve(ENGLISH), EDITED);
        Files.writeString(root.resolve(POLISH), EDITED);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertFalse(Files.exists(root.resolve(".git")));
        assertEquals(EDITED, Files.readString(root.resolve(ENGLISH)));
        assertEquals(EDITED, Files.readString(root.resolve(POLISH)));
        assertFalse(Files.exists(root.resolve(".editorconfig")));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"text", "[]", "null", "guidelines: [", "guidelines: [en]\nguidelines: [pl]", "---\n{}\n---\n{}"}
    )
    @SneakyThrows
    void rejectsUnreadableConfigurationsBeforeCreatingGit(String yaml, @TempDir Path root) {
        configured(root, "[en]");
        Files.writeString(root.resolve(ConfigurationFile.PATH), yaml);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertFalse(Files.exists(root.resolve(".git")));
    }

    @ParameterizedTest
    @CsvSource({"en, " + POLISH, "pl, " + ENGLISH})
    @SneakyThrows
    void refusesADirectoryAtAnExcludedGuidelineBeforeChangingFiles(
        String language, String excluded, @TempDir Path root
    ) {
        configured(root, "[" + language + "]");
        Files.createDirectory(root.resolve(excluded));
        Files.writeString(root.resolve(excluded).resolve("retained.txt"), EDITED);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertEquals(EDITED, Files.readString(root.resolve(excluded).resolve("retained.txt")));
        assertFalse(Files.exists(root.resolve(".git")));
    }

    @ParameterizedTest
    @CsvSource({"en, " + POLISH, "pl, " + ENGLISH})
    @SneakyThrows
    void refusesADanglingLinkAtAnExcludedGuideline(String language, String excluded, @TempDir Path root) {
        configured(root, "[" + language + "]");
        Files.createSymbolicLink(root.resolve(excluded), root.resolve("absent.adoc"));
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertTrue(Files.isSymbolicLink(root.resolve(excluded)));
        assertFalse(Files.exists(root.resolve(".git")));
    }

    @SneakyThrows
    private static void configured(Path root, String selection) {
        Path file = root.resolve(ConfigurationFile.PATH);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "version: previous\nguidelines: " + selection + "\n");
    }
}
