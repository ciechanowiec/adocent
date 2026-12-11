package eu.ciechanowiec.adocent.rule.source.recognition;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.model.ModelSession;
import eu.ciechanowiec.airness.Justification;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The recognition models the adocent JAR carries, opened once and verified against their digests.
 *
 * <p>A picture is read by two models: one finds the lines of text in it, and one reads each line.
 * The build fetches both at one pinned release, verifies every byte and packs them into the JAR, and
 * every byte is verified again before they are opened here, because a model that differs from the
 * one the verdicts were proven with is a model that reaches other verdicts.
 *
 * @param detector   the model that finds the lines of text
 * @param reader     the model that reads one line
 * @param characters the characters the reader can answer with, in the order it numbers them
 */
public record RecognitionModels(ModelSession detector, ModelSession reader, List<String> characters) {

    private static final String DETECTOR = "/models/PP-OCRv6_det_small.onnx";

    private static final String DETECTOR_DIGEST = "090f04abcd9d9a7498bc4ebf677e4cb9bdce1fe4197ddb7e529f1ef44e1ff94f";

    private static final String READER = "/models/PP-OCRv6_rec_small.onnx";

    private static final String READER_DIGEST = "6f327246b50388f3c176ae304bd95767ea6dc0c9ae92153ef8cbe210b3c14884";

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the one detector the JAR carries, so it holds one entry per process")
    private static final Map<String, RecognitionModels> LOADED = new ConcurrentHashMap<>();

    public RecognitionModels {
        characters = List.copyOf(characters);
    }

    /**
     * Names the models by their digests, so that what one pair of models read is kept apart from what
     * another pair reads.
     *
     * @return the digest of the detector and the digest of the reader, in that order
     */
    public static List<String> identity() {
        return List.of(DETECTOR_DIGEST, READER_DIGEST);
    }

    /**
     * Gives the models the JAR carries, opening them on the first call.
     *
     * @return the models
     * @throws FailedRunException when a model is missing, altered, or unreadable
     */
    static RecognitionModels installed() {
        return LOADED.computeIfAbsent(DETECTOR, detector -> read(detector, READER));
    }

    /**
     * Opens the models the JAR carries at two paths, verifying them first.
     *
     * @param detector the path of the model that finds the lines of text
     * @param reader   the path of the model that reads one line
     * @return the models
     * @throws FailedRunException when a model is missing, altered, or unreadable
     */
    static RecognitionModels read(String detector, String reader) {
        byte[] reading = new CarriedResource(reader).verified(READER_DIGEST);
        return new RecognitionModels(
            ModelSession.opened(detector, new CarriedResource(detector).verified(DETECTOR_DIGEST)),
            ModelSession.opened(reader, reading),
            characters(reader, reading)
        );
    }

    private static List<String> characters(String reader, byte[] bytes) {
        return new ModelDictionary(ByteBuffer.wrap(bytes))
            .characters()
            .orElseThrow(
                () -> new FailedRunException("The recognition model %s names no characters".formatted(reader))
            );
    }
}
