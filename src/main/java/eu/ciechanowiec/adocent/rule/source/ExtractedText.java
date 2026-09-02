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
 * well. A page-described document that carries no text layer is a document of pictures, so its
 * pages are rendered and recognized the same way, and the reading says so. What the rules do with a
 * quote they cannot find turns on that difference.
 *
 * @param file the archived source to read
 */
record ExtractedText(Path file) {

    private static final String PAGES = "pdftotext";

    private static final String ENCODING = "-enc";

    private static final String UNICODE = "UTF-8";

    private static final String SAID = "-";

    private static final Map<ArchiveState, ReadText> READ = new ConcurrentHashMap<>();

    /**
     * Reads the text of the archived source.
     *
     * @return the text and the way it was read
     */
    ReadText read() {
        return READ.computeIfAbsent(ArchiveState.of(this.file()), _ -> this.attempted());
    }

    private ReadText attempted() {
        try {
            return this.extracted();
        } catch (IOException _) {
            return ReadText.read(Optional.empty());
        }
    }

    private ReadText extracted() throws IOException {
        ArchiveKind kind = ArchiveKind.of(this.file());
        return switch (kind) {
            case PORTABLE_DOCUMENT -> this.pages();
            case IMAGE -> ReadText.recognized(new PreparedPicture(this.file()).recognized());
            case MARKUP -> ReadText.read(Optional.of(new MarkupText(Files.readString(this.file())).visible()));
            case MAIL -> ReadText.read(Optional.of(new MailText(this.file()).read()));
            case PLAIN -> ReadText.read(Optional.of(Files.readString(this.file())));
            default -> ReadText.read(Optional.of(new OfficeText(this.file(), kind).read()));
        };
    }

    /*
     * The text layer is read first, and the pages are rendered and recognized only when the whole
     * document yields none, because text read straight out of a document is exact where recognized
     * text is not.
     */
    private ReadText pages() {
        ReadText layer = ReadText.read(
            new ToolRun(List.of(PAGES, ENCODING, UNICODE, this.file().toString(), SAID)).said()
        );
        return layer.text()
            .map(_ -> layer)
            .orElseGet(() -> ReadText.recognized(new RasterizedPages(this.file()).recognized()));
    }
}
