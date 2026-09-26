package eu.ciechanowiec.adocent.facts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RuleIdTest {

    @Test
    void readsAPairOfPascalCaseNames() {
        assertEquals(
            Optional.of(new RuleId("Prose", "Repetition")), RuleId.written("Prose.Repetition")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Repetition",
            "prose.Repetition",
            "Prose.repetition",
            "Prose.",
            ".Repetition",
            "Prose.Repetition.Extra"
        }
    )
    void readsNothingFromTextThatIsNotARuleIdentifier(String written) {
        assertEquals(Optional.empty(), RuleId.written(written));
    }

    @Test
    void writesItselfAsTheGroupAndTheNameJoinedByADot() {
        assertEquals("Markup.AltText", new RuleId("Markup", "AltText").toString());
    }

    @Test
    void ordersIdentifiersByTheirWrittenForm() {
        List<RuleId> sorted = Stream.of(
            new RuleId("Prose", "Repetition"), new RuleId("Markup", "AltText")
        ).sorted().toList();
        assertEquals("Markup.AltText", sorted.getFirst().toString());
        assertTrue(sorted.getLast().toString().startsWith("Prose"));
    }
}
