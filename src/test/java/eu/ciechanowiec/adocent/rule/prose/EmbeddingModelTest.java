package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.model.ModelDirectory;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The installed model reads a sentence as a direction of the width it was trained with, reads the
 * same sentence the same way in every session, and stops the run over a missing or altered file.
 */
class EmbeddingModelTest {

    private static final String MODEL = "all-MiniLM-L6-v2_model_quantized.onnx";

    private static final String VOCABULARY = "all-MiniLM-L6-v2_vocab.txt";

    private static final String SENTENCE = "The cache is cleared whenever a record of the table changes.";

    private static final int WIDTH = 384;

    private static final int FIRST = 0;

    private static final double CLOSE = 1e-6;

    @Test
    void readsASentenceAsADirectionOfTheTrainedWidth() {
        assertEquals(WIDTH, EmbeddingModel.installed().embedding(SENTENCE).values().length);
    }

    @Test
    void readsTheSameSentenceTheSameWayTwice() {
        EmbeddingModel model = EmbeddingModel.installed();
        assertEquals(1D, model.embedding(SENTENCE).cosine(model.embedding(SENTENCE)), CLOSE);
    }

    @Test
    void readsTheSameSentenceTheSameWayInAnotherSession() {
        Path installed = ModelDirectory.installed().directory();
        assertArrayEquals(
            EmbeddingModel.at(installed).embedding(SENTENCE).values(),
            EmbeddingModel.at(installed).embedding(SENTENCE).values()
        );
    }

    @Test
    void stopsTheRunOverAMissingVocabulary(@TempDir Path directory) {
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> EmbeddingModel.at(directory));
        assertTrue(String.valueOf(stopped.getMessage()).contains("is missing"));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOverAnAlteredModel(@TempDir Path directory) {
        Path installed = ModelDirectory.installed().directory();
        Files.copy(installed.resolve(VOCABULARY), directory.resolve(VOCABULARY));
        byte[] altered = Files.readAllBytes(installed.resolve(MODEL));
        altered[FIRST] = (byte) ~altered[FIRST];
        Files.write(directory.resolve(MODEL), altered);
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> EmbeddingModel.at(directory));
        assertTrue(String.valueOf(stopped.getMessage()).contains("does not match the digest"));
    }
}
