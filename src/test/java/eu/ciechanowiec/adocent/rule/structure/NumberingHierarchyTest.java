package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The six-level hierarchy counted within each actual list context.
 */
class NumberingHierarchyTest {

    @ParameterizedTest
    @ValueSource(strings = {"*", "..", "...", "**"})
    void rejectsSkippedOpeningLevels(String marker, @TempDir Path root) {
        assertEquals(
            2, new StructureWorkspace(root).raised(
                "= Title\n\n" + marker + " first\n" + marker + " second\n", new NumberingDepth()
            ).size()
        );
    }

    @Test
    void acceptsTheFullHierarchy(@TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root).raised(
                """
                    = Title

                    . One.
                    .. Two.
                    ... Three.
                    .... Four.
                    * five,
                    ** six,
                    ** another six.
                    * another five.
                    .... Another four.
                    ... Another three.
                    .. Another two.
                    . Another one.
                    """, new NumberingDepth()
            )
        );
    }

    @Test
    void restartsWithinAnExample(@TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root).raised(
                """
                    = Title

                    . A paragraph with an example.
                    +
                    ====
                    . First example paragraph.
                    . Second example paragraph.
                    ====
                    . Another paragraph.
                    """, new NumberingDepth()
            )
        );
    }
}
