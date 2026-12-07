package eu.ciechanowiec.adocent.host;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The binary, length-delimited answer of {@code git cat-file --batch} to a list of blob names.
 *
 * <p>Each answered record must name the blob asked for at its place, declare itself a blob and hold
 * exactly the length it states. Anything else, including bytes after the last record, is refused, so
 * a reader never takes a partial or misplaced answer for the committed bytes of a file.
 */
public final class BlobBatch {

    private static final String BLOB = "blob";

    private static final String NEGATIVE = "-";

    private static final char LINE_END = '\n';

    private static final Pattern SPACE = Pattern.compile(" ");

    private static final int HEADER_FIELDS = 3;

    private static final int LENGTH_AT = 2;

    private final byte[] output;

    /**
     * Keeps a copy of what Git answered.
     *
     * @param output every byte Git wrote to standard output
     */
    public BlobBatch(byte[] output) {
        this.output = output.clone();
    }

    /**
     * Reads the bytes of each blob, in the order the blobs were asked for.
     *
     * @param objects the names of the blobs, in the order Git was given them
     * @return the bytes of each blob, at the place of its name
     * @throws FailedRunException when the answer is not one complete blob record per name
     */
    public List<byte[]> contents(List<String> objects) {
        ByteArrayInputStream stream = new ByteArrayInputStream(this.output);
        List<byte[]> contents = new ArrayList<>(objects.size());
        objects.forEach(object -> contents.add(read(stream, object)));
        if (stream.read() != -1) {
            throw new FailedRunException("Git returned unexpected trailing blob data");
        }
        return List.copyOf(contents);
    }

    private static byte[] read(ByteArrayInputStream stream, String object) {
        int length = length(stream, object);
        byte[] bytes = new byte[length];
        int read = stream.read(bytes, 0, length);
        if (Math.max(read, 0) != length || stream.read() != LINE_END) {
            throw new FailedRunException("Git returned incomplete committed blob " + object);
        }
        return bytes;
    }

    private static int length(ByteArrayInputStream stream, String object) {
        List<String> header = SPACE.splitAsStream(header(stream)).toList();
        if (header.size() != HEADER_FIELDS || !header.getFirst().equals(object) || !BLOB.equals(header.get(1))) {
            throw new FailedRunException("Git could not read committed blob " + object);
        }
        return length(header.get(LENGTH_AT));
    }

    private static int length(String value) {
        if (value.startsWith(NEGATIVE)) {
            throw new FailedRunException("Git returned a negative blob length");
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new FailedRunException("Git returned an unsupported blob length", exception);
        }
    }

    private static String header(ByteArrayInputStream stream) {
        StringBuilder header = new StringBuilder();
        int next = stream.read();
        while (next != LINE_END && next != -1) {
            header.append((char) next);
            next = stream.read();
        }
        return header.toString();
    }
}
