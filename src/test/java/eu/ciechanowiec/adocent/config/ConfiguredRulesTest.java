package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfiguredRulesTest {

    /*
     * A configuration file declares the adocent it is written for, so the declaration is written here
     * rather than by every test. What a test writes is only the part that test is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "rules:\n  LanguageTool.EN_A_VS_AN: off\n",
            "rules:\n  LanguageTool.category.STYLE: off\n",
            "languages:\n  en:\n    rules:\n      LanguageTool.EN_A_VS_AN: off\n",
            "languages:\n  pl:\n    rules:\n      LanguageTool.category.TYPOS: on\n",
            "rules:\n  Structure.HeadingPunctuation: off\n"
        }
    )
    @SneakyThrows
    void acceptsAnEntryTheRegistryAndTheSchemaBothAllow(
        CharSequence written, @TempDir Path workspace
    ) {
        configured(workspace, written);
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void refusesARuleKeyThatIsNoRuleIdentifierAtAll(@TempDir Path workspace) {
        configured(workspace, "rules:\n  Project.Missing: on\n");
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    /*
     * The identifier is written the way the schema requires one to be written, so what refuses it is
     * the pinned LanguageTool version being asked whether it declares such a rule.
     */
    @Test
    @SneakyThrows
    void refusesALanguageToolRuleThisReleaseDoesNotDeclare(@TempDir Path workspace) {
        configured(workspace, "rules:\n  LanguageTool.NO_SUCH_RULE_IS_DECLARED: off\n");
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @Test
    @SneakyThrows
    void acceptsAPolishRuleUnderThePolishEntry(@TempDir Path workspace) {
        configured(
            workspace, "languages:\n  pl:\n    rules:\n      Polish.BadWords: off\n"
        );
        assertDoesNotThrow(() -> new ProjectConfiguration(workspace).validated());
    }

    @Test
    @SneakyThrows
    void refusesAPolishRuleUnderTheEnglishEntry(@TempDir Path workspace) {
        configured(
            workspace, "languages:\n  en:\n    rules:\n      Polish.BadWords: off\n"
        );
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    /*
     * The identifier is one the pinned version declares, so the entry passes every check that asks the
     * release rather than the language. What refuses it is the Polish engine declaring no rule under
     * that name, which is the only thing that decides whether the entry could ever affect a document.
     */
    @Test
    @SneakyThrows
    void refusesAnEnglishLanguageToolRuleUnderThePolishEntry(@TempDir Path workspace) {
        configured(
            workspace, "languages:\n  pl:\n    rules:\n      LanguageTool.EN_A_VS_AN: off\n"
        );
        assertThrows(
            FailedRunException.class, () -> new ProjectConfiguration(workspace).validated()
        );
    }

    @SneakyThrows
    private static void configured(Path workspace, CharSequence written) {
        Files.createDirectories(workspace.resolve(".git"));
        Files.createDirectories(workspace.resolve(".adocent"));
        Files.writeString(workspace.resolve(".adocent/adocent.yaml"), DECLARED + written);
    }
}
