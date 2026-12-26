package eu.ciechanowiec.adocent.rule.source.git;

import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;

/**
 * The raw relationship between a working file and the blob of the assessed commit.
 */
enum GitBytes {

    /**
     * Exactly the same bytes.
     */
    SAME,

    /**
     * A text archive differs only by carriage returns before line feeds.
     */
    LINE_ENDINGS,

    /**
     * Another difference, including a working path that is not a regular file.
     */
    DIFFERENT;

    private static final Set<ArchiveKind> TEXT = Set.of(ArchiveKind.PLAIN, ArchiveKind.MARKUP, ArchiveKind.MAIL);

    static GitBytes of(Path file, byte[] committed) throws IOException {
        return Files.isRegularFile(file) ? compared(file, Files.readAllBytes(file), committed) : DIFFERENT;
    }

    private static GitBytes compared(Path file, byte[] working, byte[] committed) {
        if (Arrays.equals(working, committed)) {
            return SAME;
        }
        return TEXT.contains(ArchiveKind.of(file)) && normalized(working, committed) ? LINE_ENDINGS : DIFFERENT;
    }

    /*
     * ISO-8859-1 maps every byte to one character without replacement. This comparison changes
     * only CRLF pairs, never a character encoding, byte-order mark or other source byte.
     */
    private static boolean normalized(byte[] working, byte[] committed) {
        String local = new String(working, StandardCharsets.ISO_8859_1);
        String recorded = new String(committed, StandardCharsets.ISO_8859_1);
        return local.contains("\r\n") && lineComparisonApplies(local, recorded)
            && local.replace("\r\n", "\n").equals(recorded);
    }

    private static boolean lineComparisonApplies(String local, String recorded) {
        return !local.contains("\0") && !recorded.contains("\r");
    }
}
