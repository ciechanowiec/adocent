package eu.ciechanowiec.adocent.rule.prose;

import ai.onnxruntime.OrtException;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.model.ModelDirectory;
import eu.ciechanowiec.adocent.model.ModelSession;
import eu.ciechanowiec.adocent.model.TokenTensor;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.LongStream;

/**
 * The embedding model the runtime image carries, opened once and verified against its digest.
 *
 * <p>The model reads a sentence as the numbers its vocabulary gives the pieces of the sentence and
 * answers with a block of numbers per piece, which is pooled into one direction per sentence. The
 * build fetches the model and its vocabulary at one pinned release and verifies every byte, and so
 * does the directory they lie in before they are opened here.
 *
 * @param session    the opened model
 * @param vocabulary the pieces the model reads
 */
record EmbeddingModel(ModelSession session, WordPieces vocabulary) {

    private static final String MODEL = "all-MiniLM-L6-v2_model_quantized.onnx";

    private static final String MODEL_DIGEST = "afdb6f1a0e45b715d0bb9b11772f032c399babd23bfc31fed1c170afc848bdb1";

    private static final String VOCABULARY = "all-MiniLM-L6-v2_vocab.txt";

    private static final String VOCABULARY_DIGEST = "07eced375cec144d27c900241f3e339478dec958f92fddbc551f295c992038a3";

    private static final String PIECES = "input_ids";

    private static final String ATTENDED = "attention_mask";

    private static final String SEGMENTS = "token_type_ids";

    private static final long BATCH = 1;

    private static final long ATTENDING = 1;

    private static final long FIRST_SEGMENT = 0;

    private static final Map<Path, EmbeddingModel> LOADED = new ConcurrentHashMap<>();

    /**
     * Reads the model the run was started with, opening it on the first call.
     *
     * @return the model
     * @throws FailedRunException when no directory is named or the model or its vocabulary is
     *                            missing, altered, or unreadable
     */
    static EmbeddingModel installed() {
        return LOADED.computeIfAbsent(ModelDirectory.installed().directory(), EmbeddingModel::at);
    }

    /**
     * Opens the model lying in a directory, verifying it and its vocabulary first.
     *
     * @param directory the directory holding the model file and the vocabulary file
     * @return the model
     * @throws FailedRunException when the model or its vocabulary is missing, altered, or unreadable
     */
    static EmbeddingModel at(Path directory) {
        ModelDirectory models = new ModelDirectory(directory);
        Path vocabulary = models.verified(VOCABULARY, VOCABULARY_DIGEST);
        Path model = models.verified(MODEL, MODEL_DIGEST);
        return new EmbeddingModel(ModelSession.opened(model), WordPieces.of(vocabulary));
    }

    /**
     * Reads one sentence as a direction.
     *
     * @param text the sentence
     * @return its direction
     * @throws FailedRunException when the runtime cannot run the model over the sentence
     */
    SentenceEmbedding embedding(String text) {
        List<Long> ids = this.vocabulary().ids(text);
        long[] pieces = ids.stream().mapToLong(Long::longValue).toArray();
        long[] attended = LongStream.generate(() -> ATTENDING).limit(pieces.length).toArray();
        long[] segments = LongStream.generate(() -> FIRST_SEGMENT).limit(pieces.length).toArray();
        Map<String, TokenTensor> fed = Map.of(
            PIECES, new TokenTensor(pieces, BATCH, pieces.length),
            ATTENDED, new TokenTensor(attended, BATCH, pieces.length),
            SEGMENTS, new TokenTensor(segments, BATCH, pieces.length)
        );
        try {
            return SentenceEmbedding.pooled(this.session().run(fed));
        } catch (OrtException exception) {
            throw new FailedRunException(
                "The embedding model cannot read the sentence \"%s\": %s".formatted(text, exception.getMessage()),
                exception
            );
        }
    }
}
