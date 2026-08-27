package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * One archived container, read for the text it shows.
 *
 * <p>A word-processed document, a slide deck, a spreadsheet and an open-format document are all
 * compressed folders of marked-up parts, so reading one is choosing the parts that hold what a
 * reader would see and reading each of them the way its format holds text. A part the container does
 * not carry is passed over rather than missed, because the parts that hold footnotes, endnotes and
 * presenter notes exist only in a container that has any.
 *
 * @param file the archived container to read
 * @param kind the kind the suffix of that file puts it in
 */
record OfficeText(Path file, ArchiveKind kind) {

    private static final String SPACE = " ";

    private static final String NOTHING = "";

    private static final List<String> WORD_PARTS = List.of(
        "word/document.xml", "word/footnotes.xml", "word/endnotes.xml"
    );

    private static final List<String> SLIDE_PARTS = List.of("ppt/slides/slide", "ppt/notesSlides/");

    private static final String SHARED_STRINGS = "xl/sharedStrings.xml";

    private static final String SHEET_PARTS = "xl/worksheets/";

    private static final String OPEN_PART = "content.xml";

    private static final String XML = ".xml";

    /**
     * Reads the text of the container.
     *
     * @return the text of every part that holds any, joined with a space, and nothing at all
     *         when the file is not a compressed folder to begin with
     * @throws IOException when the container or one of its parts cannot be read
     */
    String read() throws IOException {
        try (ZipFile archive = new ZipFile(this.file().toFile())) {
            StringJoiner text = new StringJoiner(SPACE);
            for (String name : this.named(archive)) {
                text.add(this.written(unpacked(archive, name)));
            }
            return text.toString();
        } catch (ZipException _) {
            return NOTHING;
        }
    }

    private String written(String part) throws IOException {
        XmlText text = new XmlText(part);
        return switch (this.kind()) {
            case WORD, SLIDES -> text.paragraphs();
            case SHEET -> text.cells();
            default -> text.all();
        };
    }

    private List<String> named(ZipFile archive) {
        List<String> wanted = switch (this.kind()) {
            case WORD -> WORD_PARTS;
            case SLIDES -> parts(archive, SLIDE_PARTS);
            case SHEET -> parts(archive, List.of(SHARED_STRINGS, SHEET_PARTS));
            default -> List.of(OPEN_PART);
        };
        return wanted.stream()
            .filter(name -> Optional.ofNullable(archive.getEntry(name)).isPresent())
            .toList();
    }

    /*
     * The parts a container may hold any number of are listed rather than named, in the order of
     * their names, so that the text of a deck reads in the order of its slides on every machine.
     */
    private static List<String> parts(ZipFile archive, Collection<String> openings) {
        return archive.stream()
            .map(ZipEntry::getName)
            .filter(name -> name.endsWith(XML))
            .filter(name -> openings.stream().anyMatch(name::startsWith))
            .sorted()
            .toList();
    }

    private static String unpacked(ZipFile archive, String name) throws IOException {
        try (InputStream part = archive.getInputStream(archive.getEntry(name))) {
            return new String(part.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
