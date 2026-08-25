package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.Initialization;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationValidationTest {

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    @Test
    @SneakyThrows
    void acceptsAProjectRepositoryWithNoConfigurationFile(@TempDir Path workspace) {
        repositoryAt(workspace);
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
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
    void refusesACustomRuleTheRepositoryDoesNotDeclare(@TempDir Path workspace) {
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

    @SneakyThrows
    private static void repositoryAt(Path workspace) {
        Files.createDirectories(workspace.resolve(".git"));
    }

    @SneakyThrows
    private static void initialized(Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
    }

    @SneakyThrows
    private static void configured(Path workspace, CharSequence written) {
        repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(".adocent"));
        Files.writeString(workspace.resolve(CONFIGURATION), written);
    }
}
