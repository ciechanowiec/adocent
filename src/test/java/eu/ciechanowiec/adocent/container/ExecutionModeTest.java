package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/*
 * What each side supplies is what decides whether a command crosses, so the two answers are read
 * here as they stand. A further supply is covered by the image without a change to this test, and
 * left out by the host, which is what keeps a command needing it crossing.
 */
class ExecutionModeTest {

    @Test
    void suppliesNothingOnTheHost() {
        assertEquals(Set.of(), ExecutionMode.HOST.supplied());
    }

    @Test
    void suppliesEverythingInsideTheImage() {
        assertEquals(EnumSet.allOf(RuntimeSupply.class), ExecutionMode.IN_CONTAINER.supplied());
    }
}
