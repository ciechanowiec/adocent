package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What a sentence opening with no word at all does to the run it stands in.
 *
 * <p>A sentence carries no opening word where every word it is written with is masked, as one made
 * of a code span and nothing else is. Two such sentences standing next to each other repeat nothing,
 * so what they make is a run of one, and a fixture of the rule cannot show it because a fixture
 * shows what the rule objects to rather than what it lets pass in silence.
 */
class OpenerRunTest {

    @Test
    void readsTwoSentencesOpeningWithNoWordAsNoRunAtAll() {
        assertEquals(1, OpenerRun.longest(List.of("", "")).length());
    }
}
