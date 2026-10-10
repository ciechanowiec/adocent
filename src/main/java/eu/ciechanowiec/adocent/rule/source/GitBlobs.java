package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Binary, length-delimited cat-file output for one bounded group of paths.
 */
final class GitBlobs {

    private static final String BLOB = "blob";

    private static final String NEGATIVE = "-";

    private static final char LINE_END = '\n';

    private static final Pattern SPACE = Pattern.compile(" ");

    private static final int HEADER_FIELDS = 3;

    private static final int LENGTH_AT = 2;

    private final byte[] output;

    GitBlobs(byte[] output) {
        this.output = output.clone();
    }

    Map<String, GitBytes> compared(ProjectRepository repository, Map<String, String> blobs) throws IOException {
        try (InputStream stream = new ByteArrayInputStream(this.output)) {
            Map<String, GitBytes> comparisons = new HashMap<>();
            for (Map.Entry<String, String> blob : blobs.entrySet()) {
                byte[] bytes = read(stream, blob.getValue());
                Path file = repository.required(repository.root().resolve(blob.getKey())).value();
                comparisons.put(blob.getKey(), GitBytes.of(file, bytes));
            }
            if (stream.read() != -1) {
                throw new FailedRunException("Git returned unexpected trailing blob data");
            }
            return Map.copyOf(comparisons);
        }
    }

    private static byte[] read(InputStream stream, String object) throws IOException {
        int length = length(stream, object);
        byte[] bytes = stream.readNBytes(length);
        if (bytes.length != length || stream.read() != LINE_END) {
            throw new FailedRunException("Git returned incomplete committed blob " + object);
        }
        return bytes;
    }

    private static int length(InputStream stream, String object) throws IOException {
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

    private static String header(InputStream stream) throws IOException {
        StringBuilder header = new StringBuilder();
        int next = stream.read();
        while (next != LINE_END && next != -1) {
            header.append((char) next);
            next = stream.read();
        }
        return header.toString();
    }
}
