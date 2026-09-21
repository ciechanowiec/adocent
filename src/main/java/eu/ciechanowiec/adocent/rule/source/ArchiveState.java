package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * One archived file as it stood when its text was read.
 *
 * <p>Reading the text of an archived source costs a call to an external tool, a walk through a
 * compressed container, or a pass of the recognition models, and a document routinely quotes one
 * source many times and is read by more than one rule, so the text is remembered rather than read
 * again. What it is remembered under has to change whenever the bytes do, which is what the digest
 * of the bytes says, and neither the size nor the moment of the last write can say for a file
 * written over in place.
 *
 * @param file   the place of the file
 * @param size   how many bytes the file held
 * @param digest the digest of the bytes, in hexadecimal
 */
record ArchiveState(String file, long size, String digest) {

    private static final long UNREADABLE = -1;

    private static final String UNDIGESTED = "";

    private static final String ALGORITHM = "SHA-256";

    /**
     * Reads the state of a file.
     *
     * @param file the file to read the state of
     * @return the state, with the size and the digest left unread when the file cannot be asked
     */
    static ArchiveState of(Path file) {
        try {
            return required(file);
        } catch (FailedRunException _) {
            return new ArchiveState(file.toString(), UNREADABLE, UNDIGESTED);
        }
    }

    /**
     * Hashes the raw bytes for a comparison that must not accept an unreadable sentinel.
     *
     * @param file the validated archive to read
     * @return the state computed from the actual bytes, including an empty file
     * @throws FailedRunException when the bytes cannot be read or hashed
     */
    static ArchiveState required(Path file) {
        try {
            byte[] bytes = Files.readAllBytes(file);
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance(ALGORITHM).digest(bytes));
            return new ArchiveState(file.toString(), bytes.length, digest);
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new FailedRunException("The archived file %s cannot be hashed as SHA-256".formatted(file), exception);
        }
    }
}
