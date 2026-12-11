package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import org.junit.jupiter.api.Test;

/**
 * The models the JAR carries are opened once and list their characters, and a model the JAR lacks or
 * carries altered stops the run instead of reaching other verdicts.
 */
class RecognitionModelsTest {

    private static final String READER = "/models/PP-OCRv6_rec_small.onnx";

    private static final String ABSENT = "/models/no-such-model.onnx";

    private static final int CHARACTERS = 18_708;

    @Test
    void listsTheCharactersOfTheCarriedReader() {
        assertEquals(CHARACTERS, RecognitionModels.installed().characters().size());
    }

    @Test
    void opensTheCarriedModelsOncePerProcess() {
        assertSame(RecognitionModels.installed(), RecognitionModels.installed());
    }

    @Test
    void stopsTheRunOverAMissingModel() {
        FailedRunException stopped = assertThrows(
            FailedRunException.class, () -> RecognitionModels.read(ABSENT, READER)
        );
        assertTrue(String.valueOf(stopped.getMessage()).contains(ABSENT));
    }

    /*
     * The reader stands in for an altered detector: it is a model the JAR really carries, so the run
     * gets as far as the digest, and its bytes are not the ones the detector was built with.
     */
    @Test
    void stopsTheRunOverAModelThatDiffersFromTheOneItWasBuiltWith() {
        FailedRunException stopped = assertThrows(
            FailedRunException.class, () -> RecognitionModels.read(READER, READER)
        );
        assertTrue(String.valueOf(stopped.getMessage()).contains(READER + " with the digest"));
    }
}
