package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CharsetTest {

    private static final String LETTER = Character.toString(0x00E9);

    @Test
    void reportsANonAsciiLabelWithinAnExplicitlyDeclaredDrawing(@TempDir Path root) {
        assertEquals(
            List.of(3),
            new DiagramWorkspace(root).columns(
                "= Title%n%n.Diagram of the flow%n....%n+---+%n| %s |%n+---+%n....%n".formatted(LETTER),
                new Charset()
            )
        );
    }
}
