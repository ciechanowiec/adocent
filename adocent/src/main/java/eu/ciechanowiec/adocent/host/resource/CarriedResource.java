package eu.ciechanowiec.adocent.host.resource;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * One resource the adocent JAR carries.
 *
 * <p>A carried resource is present in every copy of the JAR or in none, so a copy that lost one is a
 * broken build rather than a condition a run recovers from. Resolving the resource to a {@link URL}
 * before a stream is opened puts the missing-resource check where nothing is open yet, so the absent
 * case leaves no stream behind.
 *
 * @param path the absolute path of the resource inside the JAR
 */
public record CarriedResource(String path) {

    /**
     * Gives the bytes the JAR carries at this path.
     *
     * @return the bytes of the resource
     * @throws FailedRunException when the JAR carries no resource at this path
     */
    public byte[] bytes() {
        URL carried = Optional.ofNullable(CarriedResource.class.getResource(this.path()))
            .orElseThrow(
                () -> new FailedRunException(
                    "The adocent JAR carries no resource %s".formatted(this.path())
                )
            );
        try (InputStream source = carried.openStream()) {
            return source.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(this.path()), exception);
        }
    }

    /**
     * Gives the bytes the JAR carries at this path, once they match the digest the build recorded for
     * them.
     *
     * <p>A resource that a run computes its verdicts with, such as a model or a compiled decoder, is
     * verified this way rather than trusted, because a copy that differs from the one the verdicts were
     * proven with is a copy that reaches other verdicts, and a run has to stop over that rather than
     * report them.
     *
     * @param digest the hexadecimal SHA-256 digest the build recorded for the resource
     * @return the bytes of the resource
     * @throws FailedRunException when the JAR carries no resource at this path or carries one with
     *                            another digest
     */
    public byte[] verified(String digest) {
        byte[] bytes = this.bytes();
        String carried = sha256(bytes);
        if (!carried.equals(digest)) {
            throw new FailedRunException(
                "The adocent JAR carries %s with the digest %s rather than %s".formatted(this.path(), carried, digest)
            );
        }
        return bytes;
    }

    /**
     * Gives the text the JAR carries at this path, read as UTF-8.
     *
     * @return the text of the resource
     * @throws FailedRunException when the JAR carries no resource at this path
     */
    public String text() {
        return new String(this.bytes(), StandardCharsets.UTF_8);
    }

    /**
     * Gives the text the JAR carries at this path, when this copy of the JAR carries it.
     *
     * <p>Absence is an answer here rather than a broken build. A resource written by the build for one
     * copy of the JAR and left out of another is how the two copies tell themselves apart, so a caller
     * that asks this way is asking which copy it is running in.
     *
     * @return the text of the resource, or an empty result when the JAR carries no resource at this
     *         path
     */
    public Optional<String> textIfCarried() {
        return Optional.ofNullable(CarriedResource.class.getResource(this.path()))
            .map(_ -> this.text());
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new FailedRunException("Verifying %s needs SHA-256".formatted(this.path()), exception);
        }
    }
}
