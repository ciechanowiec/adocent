package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.model.ModelDirectory;
import eu.ciechanowiec.adocent.model.ModelSession;
import eu.ciechanowiec.airness.Justification;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The recognition models the runtime image carries, opened once and verified against their digests.
 *
 * <p>A picture is read by two models: one finds the lines of text in it, and one reads each line.
 * The build fetches both at one pinned release and verifies every byte, and so does the directory
 * they lie in before they are opened here, because a model that differs from the one the verdicts
 * were proven with is a model that reaches other verdicts.
 *
 * @param detector   the model that finds the lines of text
 * @param reader     the model that reads one line
 * @param characters the characters the reader can answer with, in the order it numbers them
 */
record RecognitionModels(ModelSession detector, ModelSession reader, List<String> characters) {

    private static final String DETECTOR = "PP-OCRv6_det_small.onnx";

    private static final String DETECTOR_DIGEST = "090f04abcd9d9a7498bc4ebf677e4cb9bdce1fe4197ddb7e529f1ef44e1ff94f";

    private static final String READER = "PP-OCRv6_rec_small.onnx";

    private static final String READER_DIGEST = "6f327246b50388f3c176ae304bd95767ea6dc0c9ae92153ef8cbe210b3c14884";

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the model directory the run was started with, so it holds one entry per process")
    private static final Map<Path, RecognitionModels> LOADED = new ConcurrentHashMap<>();

    RecognitionModels {
        characters = List.copyOf(characters);
    }

    /**
     * Names the models by their digests, so that what one pair of models read is kept apart from what
     * another pair reads.
     *
     * @return the digest of the detector and the digest of the reader, in that order
     */
    static List<String> identity() {
        return List.of(DETECTOR_DIGEST, READER_DIGEST);
    }

    /**
     * Reads the models the run was started with, opening them on the first call.
     *
     * @return the models
     * @throws FailedRunException when no directory is named or a model is missing, altered, or
     *                            unreadable
     */
    static RecognitionModels installed() {
        return LOADED.computeIfAbsent(ModelDirectory.installed().directory(), RecognitionModels::at);
    }

    /**
     * Opens the models lying in a directory, verifying them first.
     *
     * @param directory the directory holding both model files
     * @return the models
     * @throws FailedRunException when a model is missing, altered, or unreadable
     */
    static RecognitionModels at(Path directory) {
        ModelDirectory models = new ModelDirectory(directory);
        Path detector = models.verified(DETECTOR, DETECTOR_DIGEST);
        Path reader = directory.resolve(READER);
        List<String> characters = characters(reader, models.bytes(READER, READER_DIGEST));
        return new RecognitionModels(ModelSession.opened(detector), ModelSession.opened(reader), characters);
    }

    private static List<String> characters(Path reader, byte[] bytes) {
        return new ModelDictionary(ByteBuffer.wrap(bytes))
            .characters()
            .orElseThrow(
                () -> new FailedRunException("The recognition model %s names no characters".formatted(reader))
            );
    }
}
