package eu.ciechanowiec.adocent.maven;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.artifact.DefaultArtifact;

/**
 * One library the application was tested with.
 *
 * @param digest      the SHA-256 digest of its archive, in lower-case hexadecimal digits
 * @param coordinates its Maven coordinates
 */
record LockedLibrary(String digest, String coordinates) {

    private static final String ALGORITHM = "SHA-256";

    private static final int PARTS = 2;

    /**
     * Reads one line of the lock, which holds the digest, a space, and the coordinates.
     *
     * @param line the line
     * @return the library it names
     */
    static LockedLibrary of(String line) {
        String[] parts = line.split(" ", PARTS);
        if (parts.length != PARTS) {
            throw new IllegalStateException("The lock of adocent holds a line without coordinates: " + line);
        }
        return new LockedLibrary(parts[0], parts[1]);
    }

    Artifact artifact() {
        return new DefaultArtifact(this.coordinates());
    }

    /**
     * Refuses a file that is not the archive the application was tested with.
     *
     * @param file the file the library was resolved to
     */
    void verified(Path file) {
        String found = digestOf(file);
        if (!found.equals(this.digest())) {
            throw new IllegalStateException(
                "%s has the SHA-256 digest %s, and adocent was released with %s, whose digest is %s".formatted(
                    file, found, this.coordinates(), this.digest()
                )
            );
        }
    }

    private static String digestOf(Path file) {
        try (
            InputStream content = Files.newInputStream(file);
            DigestInputStream digested = new DigestInputStream(content, MessageDigest.getInstance(ALGORITHM))
        ) {
            digested.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(digested.getMessageDigest().digest());
        } catch (IOException exception) {
            throw new UncheckedIOException("%s could not be read".formatted(file), exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
