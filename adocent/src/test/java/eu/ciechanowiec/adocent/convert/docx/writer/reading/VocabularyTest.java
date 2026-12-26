package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The vocabulary registers every reading under one name only.
 */
class VocabularyTest {

    @Test
    void refusesTwoReadingsRegisteredUnderOneName() {
        BlockElement reading = (_, _) -> List.of();
        FailedRunException refusal = assertThrows(
            FailedRunException.class,
            () -> Vocabulary.joined(List.of(Map.of("simpara", reading), Map.of("simpara", reading)))
        );
        assertEquals("Two DocBook readings are registered for the element <simpara>", refusal.getMessage());
    }
}
