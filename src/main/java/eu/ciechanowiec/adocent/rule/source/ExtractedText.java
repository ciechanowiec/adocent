package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The text of one archived source, read the way its suffix says to read it.
 *
 * <p>Every reading either yields text or yields nothing, and nothing is an answer rather than a
 * failure: a source no text comes out of is a source the reader has to open, which is something the
 * rules of this group can say. A file that cannot be opened, a container that is malformed, a tool
 * that is not installed and a reading that comes back blank are therefore all the same answer, since
 * in every one of them the archived source has no text a search could run over.
 *
 * <p>A picture is set apart from the rest, because the text of a picture is recognized rather than
 * read, and recognition drops and confuses characters that a reader of the picture sees perfectly
 * well. What the rules do with a quote they cannot find turns on that difference.
 *
 * @param file the archived source to read
 */
record ExtractedText(Path file) {

    private static final String PAGES = "pdftotext";

    private static final String ENCODING = "-enc";

    private static final String UNICODE = "UTF-8";

    private static final String SAID = "-";

    private static final String RECOGNITION = "tesseract";

    private static final String LANGUAGE = "-l";

    private static final String TRAINED = "eng+pol";

    private static final Map<ArchiveState, Optional<String>> READ = new ConcurrentHashMap<>();

    /**
     * Reads the text of the archived source.
     *
     * @return the text, or nothing when the source holds none a search could run over
     */
    Optional<String> read() {
        return READ.computeIfAbsent(ArchiveState.of(this.file()), _ -> this.attempted());
    }

    /**
     * Says whether the text of this source is recognized rather than read.
     *
     * @return whether the suffix of the file puts it among the pictures
     */
    boolean recognized() {
        return ArchiveKind.of(this.file()) == ArchiveKind.IMAGE;
    }

    private Optional<String> attempted() {
        try {
            return this.extracted().filter(text -> !text.isBlank());
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private Optional<String> extracted() throws IOException {
        ArchiveKind kind = ArchiveKind.of(this.file());
        String path = this.file().toString();
        return switch (kind) {
            case PORTABLE_DOCUMENT -> new ToolRun(List.of(PAGES, ENCODING, UNICODE, path, SAID)).said();
            case IMAGE -> new ToolRun(List.of(RECOGNITION, path, SAID, LANGUAGE, TRAINED)).said();
            case MARKUP -> Optional.of(new MarkupText(Files.readString(this.file())).visible());
            case MAIL -> Optional.of(new MailText(this.file()).read());
            case PLAIN -> Optional.of(Files.readString(this.file()));
            default -> Optional.of(new OfficeText(this.file(), kind).read());
        };
    }
}
