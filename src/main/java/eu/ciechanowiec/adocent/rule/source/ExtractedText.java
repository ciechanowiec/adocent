package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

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
 * <p>The readings of a run are remembered for the run, the readings of workbooks holding at most as
 * many cells together as one workbook is read into, the one asked for least recently forgotten first.
 *
 * <p>A recognized reading is kept between runs as well as within one, because a picture is
 * recognized as the same text on every run and recognizing it is the slowest reading there is.
 *
 * @param file  the archived source to read
 * @param cache what the models read in the sources of the project on earlier runs
 */
record ExtractedText(Path file, RecognitionCache cache) {

    private static final String PAGES = "pdftotext";

    private static final String ENCODING = "-enc";

    private static final String UNICODE = "UTF-8";

    private static final String SAID = "-";

    private static final ReadingMemo READ = new ReadingMemo(CellBudget.CELLS);

    /**
     * Reads the text of the archived source.
     *
     * <p>A slide archive is read directly from its slide and presenter-note entries. Hashing the
     * entire archive first would read its images and media as well, although no recognition result
     * is cached for this format. The quote gathering already reads each source once per run and
     * shares its result across the quote rules, so it needs no second cache here.
     *
     * <p>The reading is made outside the remembering rather than inside it, because a map that
     * remembers holds the entry being filled while the filling runs, and reading one source is the
     * slowest thing a rule does. Two sources whose entries fall together would otherwise be read one
     * after the other however many threads were reading. Nothing is lost by the two of them racing
     * to remember the same source, because a source is read as the same text however often it is
     * read, and the sources of a document are handed out to be read once each.
     *
     * @return the text and the way it was read
     */
    ReadText read() {
        if (ArchiveKind.of(this.file()) == ArchiveKind.SLIDES) {
            return this.attempted();
        }
        ArchiveState state = ArchiveState.of(this.file());
        return READ.recalled(state).orElseGet(() -> this.remembered(state));
    }

    /*
     * The reading two threads raced over is one reading either way, so whichever of them was
     * remembered first is the one both are answered with.
     */
    private ReadText remembered(ArchiveState state) {
        ReadText read = this.cache().remembered(state).orElseGet(() -> this.recorded(state));
        return READ.kept(state, read);
    }

    private ReadText recorded(ArchiveState state) {
        ReadText read = this.attempted();
        this.cache().remember(state, read);
        return read;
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
            default -> this.contained(kind);
        };
    }

    /*
     * A workbook is read by its cells, and every other container by the parts that hold its text.
     */
    private ReadText contained(ArchiveKind kind) throws IOException {
        return WorkbookCells.gridded(this.file())
            ? ReadText.gridded(WorkbookCells.read(this.file()))
            : ReadText.read(Optional.of(new OfficeText(this.file(), kind).read()));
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
