package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.model.Tensor;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The surest character of every step is taken, a step repeating the one before it is passed over, a
 * step of no character is dropped, and the last number stands for a space.
 */
class CtcDecodingTest {

    private static final List<String> LISTED = List.of("a", "b");

    private static final int BLANK = 0;

    private static final int FIRST = 1;

    private static final int SECOND = 2;

    private static final int SPACE = 3;

    private static final int WIDTH = 4;

    private static final int[] STEPS = {BLANK, FIRST, FIRST, BLANK, FIRST, SPACE, SECOND, SECOND};

    private static final float SURE = 0.9F;

    @Test
    void decodesTheSurestCharacterOfEveryStep() {
        float[] values = new float[STEPS.length * WIDTH];
        for (int step = 0; step < STEPS.length; step += 1) {
            values[step * WIDTH + STEPS[step]] = SURE;
        }
        Tensor answer = new Tensor(values, 1, STEPS.length, WIDTH);
        assertEquals("aa b", CtcDecoding.of(LISTED).decoded(answer));
    }
}
