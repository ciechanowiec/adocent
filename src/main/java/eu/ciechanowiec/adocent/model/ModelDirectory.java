package eu.ciechanowiec.adocent.model;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * The directory the models lie in, named by the property the runtime image and the build set.
 *
 * <p>Nothing but that property names the directory: neither the configuration file nor an
 * environment variable can point a run at other models. Every model is verified against the digest
 * the build recorded before it is opened, because a model that differs from the one the verdicts
 * were proven with is a model that reaches other verdicts, and a run has to stop over that rather
 * than report them.
 *
 * @param directory the directory holding the model files
 */
public record ModelDirectory(Path directory) {

    /**
     * The system property that names the directory.
     */
    public static final String PROPERTY = "adocent.models";

    private static final String ALGORITHM = "SHA-256";

    private static final String UNNAMED = "No directory of models is named by the property " + PROPERTY;

    /**
     * Reads the directory the run was started with.
     *
     * @return the directory
     * @throws FailedRunException when no directory is named
     */
    public static ModelDirectory installed() {
        return Optional.ofNullable(System.getProperty(PROPERTY))
            .map(Path::of)
            .map(ModelDirectory::new)
            .orElseThrow(() -> new FailedRunException(UNNAMED));
    }

    /**
     * Verifies one model file against its digest.
     *
     * @param name   the file name of the model inside the directory
     * @param digest the hexadecimal SHA-256 digest the build recorded for it
     * @return the path of the verified model
     * @throws FailedRunException when the model is missing, altered, or unreadable
     */
    public Path verified(String name, String digest) {
        this.bytes(name, digest);
        return this.directory().resolve(name);
    }

    /**
     * Reads one model file after verifying it against its digest.
     *
     * @param name   the file name of the model inside the directory
     * @param digest the hexadecimal SHA-256 digest the build recorded for it
     * @return every byte of the model
     * @throws FailedRunException when the model is missing, altered, or unreadable
     */
    public byte[] bytes(String name, String digest) {
        Path model = this.directory().resolve(name);
        if (!Files.isRegularFile(model)) {
            throw new FailedRunException("The model %s is missing".formatted(model));
        }
        byte[] bytes = bytesOf(model);
        if (!HexFormat.of().formatHex(digestOf(bytes)).equals(digest)) {
            throw new FailedRunException("The model %s does not match the digest %s".formatted(model, digest));
        }
        return bytes;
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
            throw new FailedRunException(
                "The model %s could not be opened: %s".formatted(model, exception.getMessage()), exception
            );
        }
    }
}
