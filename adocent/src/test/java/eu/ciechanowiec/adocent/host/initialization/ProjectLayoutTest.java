package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectLayoutTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "README-guideline-writing.adoc",
            "README-guideline-writing.pl.adoc",
            ".agents/skills/guideline-review/SKILL.md",
            ".agents/skills/guideline-review/agents/openai.yaml",
            ".agents/skills/guideline-review/rules.md",
            ".agents/skills/guideline-review/rules.pl.md"
        }
    )
    void marksTheContentAdocentFixesAsControlled(String path) {
        assertEquals(Optional.of(FileState.CONTROLLED), new ProjectLayout().stateOf(path));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/adocent.yaml",
            ".adocent/vocabulary.txt",
            ".adocent/resources/visuals/.gitkeep",
            ".adocent/resources/sources/.gitkeep",
            ".adocent/resources/conversion/.gitkeep"
        }
    )
    void marksTheConfigurationVocabularyAndGitkeepFilesAsInitialized(String path) {
        assertEquals(Optional.of(FileState.INITIALIZED), new ProjectLayout().stateOf(path));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/rules/NoShouting.java",
            ".adocent/rules/.gitkeep",
            ".adocent/resources/visuals/diagram.png",
            ".adocent/resources/conversion/theme.yml",
            ".adocent/anything.txt",
            ".adocent/adocent.schema.json"
        }
    )
    void marksEveryOtherFileUnderTheAdocentDirectoryAsForeign(String path) {
        assertEquals(Optional.of(FileState.FOREIGN), new ProjectLayout().stateOf(path));
    }

    @Test
    void marksTheReadmeAsATemplate() {
        assertEquals(Optional.of(FileState.TEMPLATE), new ProjectLayout().stateOf("README.adoc"));
    }

    @ParameterizedTest
    @ValueSource(strings = {".editorconfig", ".gitattributes", ".gitignore"})
    void marksTheFilesThatGovernTheRootAsGuarded(String path) {
        assertEquals(Optional.of(FileState.GUARDED), new ProjectLayout().stateOf(path));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"docs/README.adoc", "src/main/java/Example.java", ".adocentish/file.txt", "docs/.gitignore",
            ".agents/skills/other/SKILL.md"}
    )
    void reachesNoFileOutsideTheLayout(String path) {
        assertEquals(Optional.empty(), new ProjectLayout().stateOf(path));
    }

    @Test
    void namesFourControlledFilesFiveInitializedFilesAndOneTemplate() {
        ProjectLayout layout = new ProjectLayout();
        assertEquals(4, layout.controlledFiles().size());
        assertEquals(5, layout.initializedFiles().size());
        assertEquals(List.of("README.adoc"), layout.templateFiles());
    }

    @Test
    void namesEveryDirectoryTheLayoutNeeds() {
        assertEquals(8, new ProjectLayout().directories().size());
    }

    @Test
    void requiresDistinctSiblingContentsOnlyForVisualsAndSources() {
        assertEquals(
            List.of(".adocent/resources/visuals", ".adocent/resources/sources"),
            new ProjectLayout().distinctDirectories()
        );
    }
}
