package eu.ciechanowiec.adocent.preview;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * The state of one file, written so that two readings of the same bytes agree and of any others don't.
 *
 * <p>The state is the SHA-256 digest of the bytes, or a word saying there are none to digest. Both
 * sides of the exchange read a state the same way, which is what lets the copy of adocent inside the
 * image tell whether it sees the file the host saw.
 *
 * @param file the file to read
 */
public record FileDigest(Path file) {

    /**
     * The state of a file that isn't there, or isn't a regular file.
     */
    public static final String ABSENT = "absent";

    /**
     * The state of a file that is there and can't be read.
     */
    public static final String UNREADABLE = "unreadable";

    private static final String ALGORITHM = "SHA-256";

    /**
     * Reads the state of the file.
     *
     * @return the digest of the bytes of the file in hexadecimal, {@link #ABSENT}, or
     *         {@link #UNREADABLE}
     */
    public String value() {
        return Files.isRegularFile(this.file(), LinkOption.NOFOLLOW_LINKS) ? read(this.file()) : ABSENT;
    }

    private static String read(Path file) {
        try (InputStream read = Files.newInputStream(file)) {
            return HexFormat.of().formatHex(digested(read));
        } catch (IOException _) {
            return UNREADABLE;
        }
    }

    private static byte[] digested(InputStream read) throws IOException {
        MessageDigest digest = algorithm();
        try (DigestInputStream through = new DigestInputStream(read, digest)) {
            through.transferTo(OutputStream.nullOutputStream());
        }
        return digest.digest();
    }

    /*
     * Every runtime adocent runs on carries the algorithm, so its absence is a broken runtime rather
     * than a state of a file.
     */
    private static MessageDigest algorithm() {
        try {
            return MessageDigest.getInstance(ALGORITHM);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("The runtime carries no %s".formatted(ALGORITHM), exception);
        }
    }
}
