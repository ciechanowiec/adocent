package eu.ciechanowiec.adocent.convert.docx.writer.look;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import lombok.experimental.UtilityClass;

/**
 * The name a bookmark carries for an identifier of the document.
 *
 * <p>A word processor accepts a bookmark name that opens with a letter and is at most forty
 * characters long. An identifier of that shape names its bookmark as it is. Any other identifier is
 * named by the letter X followed by the hexadecimal SHA-1 digest of the identifier without its first
 * digit, which is forty characters again, so the same identifier always yields the same name and a
 * link to it finds its bookmark.
 */
@UtilityClass
public final class BookmarkName {

    private static final int LONGEST = 40;

    private static final String HASHED = "X";

    private static final String DIGEST = "SHA-1";

    /**
     * Names the bookmark of one identifier.
     *
     * @param identity the identifier of the document
     * @return the name of its bookmark
     */
    public static String of(String identity) {
        boolean usable = !identity.isEmpty() && Character.isLetter(identity.codePointAt(0))
            && identity.codePointCount(0, identity.length()) <= LONGEST;
        return usable ? identity : HASHED + digest(identity, DIGEST).substring(1);
    }

    /**
     * Gives the hexadecimal digest of the encoded characters of an identifier.
     *
     * @param identity  the identifier
     * @param algorithm the digest algorithm
     * @return the digest
     * @throws FailedRunException when the runtime offers no such algorithm
     */
    static String digest(String identity, String algorithm) {
        try {
            byte[] digest = MessageDigest.getInstance(algorithm).digest(identity.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new FailedRunException("Naming a DOCX bookmark needs %s".formatted(algorithm), exception);
        }
    }
}
