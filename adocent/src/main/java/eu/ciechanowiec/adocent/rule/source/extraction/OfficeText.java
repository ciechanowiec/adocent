package eu.ciechanowiec.adocent.rule.source.extraction;

import eu.ciechanowiec.adocent.rule.source.markup.BoundedInput;
import eu.ciechanowiec.adocent.rule.source.markup.DocumentParagraph;
import eu.ciechanowiec.adocent.rule.source.markup.OpenContainer;
import eu.ciechanowiec.adocent.rule.source.markup.XmlText;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.rule.source.section.HeadingStyles;
import eu.ciechanowiec.adocent.rule.source.section.SourceSections;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * One archived container, read for the text it shows.
 *
 * <p>A word-processed document, a slide deck and an open-format document or presentation are all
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

    private static final String WORD_BODY = "word/document.xml";

    private static final List<String> WORD_PARTS = List.of(WORD_BODY, "word/footnotes.xml", "word/endnotes.xml");

    private static final List<String> SLIDE_PARTS = List.of("ppt/slides/slide", "ppt/notesSlides/");

    private static final String OPEN_PART = "content.xml";

    private static final String XML = ".xml";

    private static final String STYLES = "word/styles.xml";

    /**
     * Reads the text of the container.
     *
     * <p>The body of a word-processed document and the one part of an open-format text are read
     * paragraph by paragraph, and the text is those paragraphs joined, so that the sections cut out of
     * them for a locator naming one are stretches of the very text the quote is searched in.
     *
     * @return the text of every part that holds any, joined with a space, with the sections of a
     *         word-processed document or an open-format text, and nothing at all when the file is not
     *         a compressed folder to begin with
     * @throws IOException when the container or one of its parts cannot be read, or its parts
     *                     inflate past {@link BoundedInput#LARGEST} bytes together
     */
    ReadText read() throws IOException {
        try (ZipFile opened = new ZipFile(this.file().toFile())) {
            OpenContainer archive = new OpenContainer(opened);
            Map<String, List<DocumentParagraph>> parts = new LinkedHashMap<>();
            for (String name : this.named(archive)) {
                parts.put(name, this.written(archive, name));
            }
            String text = parts.values()
                .stream()
                .map(paragraphs -> XmlText.joined(paragraphs.stream().map(DocumentParagraph::text).toList()))
                .collect(Collectors.joining(SPACE));
            return ReadText.sectioned(text, this.sections(archive, parts));
        } catch (ZipException _) {
            return ReadText.read(Optional.of(NOTHING));
        }
    }

    /*
     * The sections of the body of a word-processed document or an open-format text, and of no other
     * container.
     */
    private Optional<SourceSections> sections(
        OpenContainer archive, Map<String, List<DocumentParagraph>> parts
    ) throws IOException {
        Optional<List<DocumentParagraph>> body = Optional.of(this.file())
            .filter(SourceSections::headed)
            .flatMap(_ -> Optional.ofNullable(parts.get(this.kind() == ArchiveKind.WORD ? WORD_BODY : OPEN_PART)));
        return body.isPresent()
            ? Optional.of(SourceSections.of(body.orElseThrow(), styles(archive)))
            : Optional.empty();
    }

    /*
     * A part is read event by event straight from its inflated bytes, and refused once the parts of
     * the container read so far inflate past the most one container is read to, because a container
     * can compress almost any amount of repeated bytes into almost none.
     */
    private List<DocumentParagraph> written(OpenContainer archive, String name) throws IOException {
        try (InputStream part = archive.part(archive.entry(name).orElseThrow())) {
            XMLStreamReader read = XmlText.streamed(part);
            return switch (this.kind()) {
                case WORD, SLIDES -> XmlText.styled(read);
                default -> XmlText.headed(read);
            };
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
    }

    /*
     * The paragraph styles of a word-processed document, which an open-format text and a document
     * keeping no styles part do without.
     */
    private static HeadingStyles styles(OpenContainer archive) throws IOException {
        Optional<ZipEntry> part = archive.entry(STYLES);
        if (part.isEmpty()) {
            return HeadingStyles.none();
        }
        try (InputStream read = archive.part(part.orElseThrow())) {
            return HeadingStyles.read(read);
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
    }

    private List<String> named(OpenContainer archive) {
        List<String> wanted = switch (this.kind()) {
            case WORD -> WORD_PARTS;
            case SLIDES -> parts(archive);
            default -> List.of(OPEN_PART);
        };
        return wanted.stream()
            .filter(name -> archive.entry(name).isPresent())
            .toList();
    }

    /*
     * The slides and presenter notes a deck may hold any number of are listed rather than named, in
     * the order of their names, so that the text of a deck reads in the order of its slides on every
     * machine.
     */
    private static List<String> parts(OpenContainer archive) {
        return archive.names()
            .filter(name -> name.endsWith(XML))
            .filter(name -> SLIDE_PARTS.stream().anyMatch(name::startsWith))
            .sorted()
            .toList();
    }
}
