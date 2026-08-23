package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectLayoutTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "README-guideline-writing.adoc",
            ".adocent/adocent.schema.json",
            ".adocent/rules/.gitkeep",
            ".adocent/resources/visuals/.gitkeep",
            ".adocent/resources/sources/.gitkeep",
            ".adocent/resources/conversion/.gitkeep"
        }
    )
    void marksTheContentAdocentFixesAsControlled(String path) {
        assertEquals(Optional.of(FileState.CONTROLLED), new ProjectLayout().stateOf(path));
    }

    @ParameterizedTest
    @ValueSource(strings = {".adocent/adocent.yaml", ".adocent/vocabulary.txt"})
    void marksTheConfigurationAndVocabularyAsInitialized(String path) {
        assertEquals(Optional.of(FileState.INITIALIZED), new ProjectLayout().stateOf(path));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/rules/NoShouting.java",
            ".adocent/resources/visuals/diagram.png",
            ".adocent/resources/conversion/theme.yml",
            ".adocent/anything.txt"
        }
    )
    void marksEveryOtherFileUnderTheAdocentDirectoryAsForeign(String path) {
        assertEquals(Optional.of(FileState.FOREIGN), new ProjectLayout().stateOf(path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"README.adoc", "src/main/java/Example.java", ".adocentish/file.txt"})
    void reachesNoFileOutsideTheLayout(String path) {
        assertEquals(Optional.empty(), new ProjectLayout().stateOf(path));
    }

    @Test
    void namesSixControlledFilesAndTwoInitializedFiles() {
        ProjectLayout layout = new ProjectLayout();
        assertEquals(6, layout.controlledFiles().size());
        assertEquals(2, layout.initializedFiles().size());
    }

    @Test
    void namesEveryDirectoryTheLayoutNeeds() {
        assertEquals(6, new ProjectLayout().directories().size());
    }
}
