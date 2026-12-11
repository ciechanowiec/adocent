package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.initialization.Initialization;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationValidationTest {

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    /*
     * A configuration file declares the adocent it is written for, so the declaration is written here
     * rather than by every test. What a test writes is only the part that test is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    @Test
    @SneakyThrows
    void refusesAProjectRepositoryWithNoConfigurationFile(@TempDir Path workspace) {
        repositoryAt(workspace);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("Run 'adocent init'"));
    }

    @Test
    @SneakyThrows
    void acceptsTheConfigurationTheInitializationCommandWrites(@TempDir Path workspace) {
        initialized(workspace);
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void refusesAFragmentThatIsBlank(@TempDir Path workspace) {
        configured(workspace, "document:\n  header: |-\n    \n");
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void refusesAnHtmlFragmentWithoutItsConditional(@TempDir Path workspace) {
        configured(
            workspace, "document:\n  htmlFooter: |-\n    <script></script>\n"
        );
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("htmlFooter"));
    }

    @Test
    @SneakyThrows
    void refusesAnAboutFragmentHoldingTwoLevelOneHeadings(@TempDir Path workspace) {
        configured(
            workspace, "document:\n  about: |-\n    == About\n\n    == Also About\n"
        );
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void refusesARuleOfTheProjectGroup(@TempDir Path workspace) {
        configured(workspace, "rules:\n  Project.NoShouting: off\n");
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("Project.NoShouting"));
    }

    @Test
    @SneakyThrows
    void refusesAnEnglishRuleUnderThePolishEntry(@TempDir Path workspace) {
        configured(
            workspace, "languages:\n  pl:\n    rules:\n      English.Contractions: off\n"
        );
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("English.Contractions"));
    }

    @Test
    @SneakyThrows
    void acceptsALanguageNeutralRuleUnderALanguageEntry(@TempDir Path workspace) {
        configured(
            workspace, "languages:\n  pl:\n    rules:\n      Structure.HeadingPunctuation: on\n"
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void refusesAConfiguredPathOutsideTheProjectRepository(@TempDir Path workspace) {
        configured(
            workspace, "convert:\n  pdf:\n    theme: ../outside/theme.yml\n"
        );
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void refusesAConfiguredPathReachedThroughASymbolicLink(@TempDir Path workspace) {
        repositoryAt(workspace);
        Path real = Files.createDirectories(workspace.resolve("themes"));
        Files.createSymbolicLink(workspace.resolve("link"), real);
        configured(
            workspace, "convert:\n  pdf:\n    theme: link/theme.yml\n"
        );
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void acceptsAConfiguredPathInsideTheProjectRepository(@TempDir Path workspace) {
        configured(
            workspace,
            "convert:\n  pdf:\n    theme: .adocent/resources/conversion/theme.yml\n"
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void checksTheSchemaBeforeReadingAnyValueOutOfTheFile(@TempDir Path workspace) {
        configured(workspace, "document:\n  header: 7\n");
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("configuration schema"));
    }

    @Test
    @SneakyThrows
    void refusesToRunOutsideAGitRepository(@TempDir Path workspace) {
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    /*
     * A configuration file written for another adocent is answered by naming that, rather than by the
     * first thing further down the file that this adocent no longer reads the way the file expects.
     */
    @Test
    @SneakyThrows
    void namesTheVersionMismatchAheadOfADefectFurtherDownTheFile(@TempDir Path workspace) {
        repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(".adocent"));
        Files.writeString(
            workspace.resolve(CONFIGURATION), "version: 0.0.0\nrules:\n  LanguageTool.NO_SUCH_RULE_IS_DECLARED: off\n"
        );
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
        String reported = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(reported.contains("0.0.0"), reported);
        assertFalse(reported.contains("NO_SUCH_RULE_IS_DECLARED"), reported);
    }

    @SneakyThrows
    private static void repositoryAt(Path workspace) {
        Files.createDirectories(workspace.resolve(".git"));
    }

    @SneakyThrows
    private static void initialized(Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        new Initialization(workspace, IsolatedAccount.configured()).performed();
    }

    @SneakyThrows
    private static void configured(Path workspace, CharSequence written) {
        repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(".adocent"));
        Files.writeString(workspace.resolve(CONFIGURATION), DECLARED + written);
    }
}
