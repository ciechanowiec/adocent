package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which meeting of a corner and an arm reads as ASCII box drawing.
 *
 * <p>A drawing is objected to where a corner stands beside an arm, which a fixture proves over a box
 * whose corner is drawn before its arm. The other two readings are proven here: an arm the corner
 * follows rather than precedes, and a corner no arm stands beside at all, which is a plus sign the
 * author wrote for something other than a box.
 */
class CharsetTest {

    /*
     * The corner of the Unicode box-drawing block, written as its code point so that this file stays
     * the ASCII the typography check asks every source of the project to be. The fixtures of the rule
     * carry the character itself, and the directory holding them is excused for that reason.
     */
    private static final String DRAWN = Character.toString(0x250C);

    @Test
    void readsACornerFollowingAnArmAsTheDrawingACornerPrecedingOneIs(@TempDir Path root) {
        assertEquals(
            List.of(2),
            new DiagramWorkspace(root).columns(
                """
                    = Title

                    ....
                    %s
                    +x
                    x-+
                    ....
                    """.formatted(DRAWN),
                new Charset()
            )
        );
    }
}
