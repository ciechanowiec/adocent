package eu.ciechanowiec.adocent.rule.source.mail;

import eu.ciechanowiec.adocent.rule.source.markup.BoundedInput;
import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The most one archived message is read into: how large the file, how deep its parts, how many of
 * them, how long one header block and how many characters of text.
 *
 * <p>A message is small on disk and can be expensive once read, because its parts nest inside one
 * another and one part may enclose a whole further message. Reading one built that way would take
 * whatever stack or memory there is and end the whole run with it. A message that asks for more than
 * these limits is therefore read as no text at all, which the rules report as a source to be verified
 * by eye, the way they report any other source no text comes out of.
 *
 * <p>The limits are the largest part a container is read to, for the file and for all the enclosed
 * messages it decodes together, sixty-four levels of nesting, ten thousand parts, one mebibyte of
 * headers in one block and the characters one workbook is read into.
 */
public final class MailBudget {

    /**
     * The deepest a part may stand below the message the file holds.
     */
    public static final int DEPTH = 64;

    /**
     * The most parts one file is read into, the messages it encloses included.
     */
    public static final long PARTS = 10_000;

    /**
     * The most characters one header block is read to.
     */
    public static final int HEAD = 1024 * 1024;

    private final AtomicLong parts;

    private final AtomicLong characters;

    private final AtomicLong decoded;

    /**
     * Opens an unspent budget for one file.
     */
    public MailBudget() {
        this.parts = new AtomicLong();
        this.characters = new AtomicLong();
        this.decoded = new AtomicLong();
    }

    /**
     * Refuses a file larger than a message is read from.
     *
     * @param bytes the size of the file
     * @throws IOException when the file is larger than {@link BoundedInput#LARGEST} bytes
     */
    void file(long bytes) throws IOException {
        within(bytes <= BoundedInput.LARGEST, "The message is larger than %d bytes".formatted(BoundedInput.LARGEST));
    }

    /**
     * Charges one part standing at a depth to the budget, before it is read.
     *
     * @param depth how many levels the part stands below the message the file holds
     * @throws IOException when the part stands too deep or the file has asked for too many parts
     */
    void part(int depth) throws IOException {
        within(depth <= DEPTH, "The message nests its parts more than %d levels deep".formatted(DEPTH));
        within(this.parts.incrementAndGet() <= PARTS, "The message holds more than %d parts".formatted(PARTS));
    }

    /**
     * Refuses a header block longer than one is read to.
     *
     * @param length how many characters the block holds
     * @throws IOException when the block is longer than {@link #HEAD} characters
     */
    void head(int length) throws IOException {
        within(length <= HEAD, "The message holds a header block of more than %d characters".formatted(HEAD));
    }

    /**
     * Charges an enclosed message about to be decoded out of its transfer encoding to the budget.
     *
     * <p>A message enclosed in base64 or the quoted-printable form inside another is decoded again at
     * every level it stands at, so what all the decoding of one file together reads is held to the
     * largest part a container is read to, however deep the enclosing goes.
     *
     * @param length how many characters of the encoded body are about to be decoded
     * @throws IOException when the file has asked for more decoding than that
     */
    void decoded(long length) throws IOException {
        within(
            this.decoded.addAndGet(length) <= BoundedInput.LARGEST,
            "The message encloses more than %d bytes of encoded messages".formatted(BoundedInput.LARGEST)
        );
    }

    /**
     * Charges text about to be kept to the budget.
     *
     * @param text the text, collapsed
     * @throws IOException when the file has asked for more characters than a message is read into
     */
    void text(CharSequence text) throws IOException {
        within(
            this.characters.addAndGet(text.length()) <= CellBudget.CHARACTERS,
            "The message holds more than %d characters of text".formatted(CellBudget.CHARACTERS)
        );
    }

    private static void within(boolean allowed, String refusal) throws IOException {
        if (!allowed) {
            throw new IOException(refusal);
        }
    }
}
