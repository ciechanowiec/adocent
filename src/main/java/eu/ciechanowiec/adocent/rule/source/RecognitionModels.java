package eu.ciechanowiec.adocent.rule.source;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The recognition models the runtime image carries, opened once and verified against their digests.
 *
 * <p>A picture is read by two models: one finds the lines of text in it, and one reads each line.
 * The build fetches both at one pinned release and verifies every byte, and so does this before
 * opening them, because a model that differs from the one the verdicts were proven with is a
 * model that reaches other verdicts, and a run has to stop over that rather than report them. The
 * directory the models lie in is named by the property the runtime image and the build set, and
 * nothing else names it.
 *
 * @param detector   the model that finds the lines of text
 * @param reader     the model that reads one line
 * @param characters the characters the reader can answer with, in the order it numbers them
 */
record RecognitionModels(ModelSession detector, ModelSession reader, List<String> characters) {

    static final String DIRECTORY = "adocent.models";

    private static final String DETECTOR = "PP-OCRv6_det_small.onnx";

    private static final String DETECTOR_DIGEST = "090f04abcd9d9a7498bc4ebf677e4cb9bdce1fe4197ddb7e529f1ef44e1ff94f";

    private static final String READER = "PP-OCRv6_rec_small.onnx";

    private static final String READER_DIGEST = "6f327246b50388f3c176ae304bd95767ea6dc0c9ae92153ef8cbe210b3c14884";

    private static final String ALGORITHM = "SHA-256";

    private static final String UNNAMED = "No directory of recognition models is named by the property " + DIRECTORY;

    private static final String UNOPENED = "The recognition models in %s could not be opened: %s";

    private static final Map<Path, RecognitionModels> LOADED = new ConcurrentHashMap<>();

    RecognitionModels {
        characters = List.copyOf(characters);
    }

    /**
     * Reads the models the run was started with, opening them on the first call.
     *
     * @return the models
     * @throws FailedRunException when no directory is named or a model is missing, altered, or
     *                            unreadable
     */
    static RecognitionModels installed() {
        Path directory = Optional.ofNullable(System.getProperty(DIRECTORY))
            .map(Path::of)
            .orElseThrow(() -> new FailedRunException(UNNAMED));
        return LOADED.computeIfAbsent(directory, RecognitionModels::at);
    }

    /**
     * Opens the models lying in a directory, verifying them first.
     *
     * @param directory the directory holding both model files
     * @return the models
     * @throws FailedRunException when a model is missing, altered, or unreadable
     */
    static RecognitionModels at(Path directory) {
        Path detector = verified(directory.resolve(DETECTOR), DETECTOR_DIGEST);
        Path reader = verified(directory.resolve(READER), READER_DIGEST);
        List<String> characters = new ModelDictionary(ByteBuffer.wrap(bytesOf(reader)))
            .characters()
            .orElseThrow(
                () -> new FailedRunException("The recognition model %s names no characters".formatted(reader))
            );
        MutedErrorStream.muted(OrtEnvironment::getEnvironment);
        try {
            return new RecognitionModels(new ModelSession(detector), new ModelSession(reader), characters);
        } catch (OrtException exception) {
            throw new FailedRunException(UNOPENED.formatted(directory, exception.getMessage()), exception);
        }
    }

    private static Path verified(Path model, String digest) {
        if (!Files.isRegularFile(model)) {
            throw new FailedRunException("The recognition model %s is missing".formatted(model));
        }
        if (!HexFormat.of().formatHex(digestOf(bytesOf(model))).equals(digest)) {
            throw new FailedRunException(
                "The recognition model %s does not match the digest %s".formatted(model, digest)
            );
        }
        return model;
    }

    private static byte[] digestOf(byte[] bytes) {
        try {
            return MessageDigest.getInstance(ALGORITHM).digest(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static byte[] bytesOf(Path model) {
        try {
            return Files.readAllBytes(model);
        } catch (IOException exception) {
            throw new FailedRunException(UNOPENED.formatted(model, exception.getMessage()), exception);
        }
    }
}
