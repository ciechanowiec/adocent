package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * One part of a container, read for the text a reader of the container would see.
 *
 * <p>The two readings are the two ways the document formats hold text. A word-processed document and
 * a slide deck put the text of one paragraph in runs that split mid-word, so the runs of a paragraph
 * join without a separator and the paragraphs join with a space. An open-format text or presentation
 * keeps everything in one part, so all of its text is read, and a change of format or an escaped
 * character inside a paragraph parts nothing there either. Either reading keeps the paragraphs apart,
 * each with what it names about being a heading, so the sections of a document are cut out of the
 * same paragraphs its text is joined from. A workbook is read by its cells instead, from parts opened
 * here with the same refusals.
 *
 * <p>The part is parsed rather than searched, and the parser is given neither a document type nor an
 * external entity, so a container built to make the parser fetch something reaches nothing and a
 * container that is malformed at all fails here rather than somewhere later.
 *
 * @param written the part, as text
 */
public record XmlText(String written) {

    private static final String PARAGRAPH = "p";

    private static final String RUN = "t";

    private static final String OFFICE_RUN = "r";

    private static final Set<String> BREAK = Set.of("br", "tab", "cr");

    private static final String NONE = "";

    private static final String SPACE = " ";

    private static final String STYLE = "pStyle";

    private static final String OUTLINE = "outlineLvl";

    private static final String VALUE = "val";

    private static final String CHANGE = "pPrChange";

    private static final String HEADING = "h";

    private static final String LEVEL = "outline-level";

    private static final String NOTE = "note";

    private static final Set<String> SPACED = Set.of("s", "tab", "line-break", "note-citation", "note-body");

    private static final Set<String> ENDED = Set.of(PARAGRAPH, "note-citation", "note-body");

    private static final int BODY = 9;

    private static final Pattern DIGITS = Pattern.compile("[0-9]{1,3}");

    /**
     * Reads the part as paragraphs of runs, each with the style and the outline level it names for
     * itself.
     *
     * <p>A paragraph element closes the paragraph being built, so the text before the first one and
     * the text of a paragraph nested in another stand as paragraphs of their own, exactly as the text
     * of the part is joined.
     *
     * @return the paragraphs, in the order they are written
     * @throws IOException when the part is not well-formed
     */
    public List<DocumentParagraph> styled() throws IOException {
        return styled(this.opened());
    }

    /**
     * Reads a part opened for reading one event at a time as paragraphs of runs, as {@link #styled()}
     * reads a part held whole.
     *
     * @param read the reader, standing before the first event of the part
     * @return the paragraphs, in the order they are written
     * @throws IOException when the part is not well-formed or its bytes cannot be read
     */
    public static List<DocumentParagraph> styled(XMLStreamReader read) throws IOException {
        List<DocumentParagraph> paragraphs = new ArrayList<>();
        Building building = new Building();
        try {
            while (read.hasNext()) {
                paragraphed(read, paragraphs, building);
            }
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
        paragraphs.add(building.closed());
        return List.copyOf(paragraphs);
    }

    /*
     * A paragraph element closes the paragraph being built, the style and outline level a paragraph
     * names are its own, and every other event contributes to it whatever text it carries. The
     * properties a tracked change records as the ones a paragraph had before are passed over whole,
     * since a paragraph changed from a heading to body text names no style of its own.
     */
    private static void paragraphed(
        XMLStreamReader read, Collection<DocumentParagraph> paragraphs, Building building
    ) throws XMLStreamException {
        String name = started(read);
        if (PARAGRAPH.equals(name)) {
            paragraphs.add(building.closed());
        } else {
            propertied(read, name, building);
        }
    }

    private static void propertied(XMLStreamReader read, String name, Building building) throws XMLStreamException {
        if (STYLE.equals(name)) {
            building.style(value(read, VALUE));
        } else {
            outlined(read, name, building);
        }
    }

    private static void outlined(XMLStreamReader read, String name, Building building) throws XMLStreamException {
        if (OUTLINE.equals(name)) {
            building.outline(value(read, VALUE).flatMap(XmlText::number).map(XmlText::level));
        } else {
            changed(read, name, building);
        }
    }

    private static void changed(XMLStreamReader read, String name, Building building) throws XMLStreamException {
        if (CHANGE.equals(name)) {
            skipped(read);
        } else {
            building.add(run(read, name));
        }
    }

    /*
     * Reads past the element the reader stands at, to its end.
     */
    private static void skipped(XMLStreamReader read) throws XMLStreamException {
        int depth = 1;
        while (depth > 0) {
            int event = read.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                depth++;
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                depth--;
            }
        }
    }

    /**
     * Reads every piece of text the part holds, set apart at each heading of an open-format text.
     *
     * <p>A heading is a paragraph of its own at the outline level it names, the first level when it
     * names none, and the text between two headings is one paragraph that is no heading. The pieces
     * of one paragraph are joined as they are shown, without a space where only a change of format or
     * an escaped character parts them. A space stands where a space, a tab or a line break element
     * does, after every paragraph, and around the citation and the body of a note. The name of a
     * heading is read the same way, without the note it may carry.
     *
     * @return the paragraphs, in the order they are written
     * @throws IOException when the part is not well-formed
     */
    public List<DocumentParagraph> headed() throws IOException {
        return headed(this.opened());
    }

    /**
     * Reads a part opened for reading one event at a time as paragraphs set apart at each heading, as
     * {@link #headed()} reads a part held whole.
     *
     * @param read the reader, standing before the first event of the part
     * @return the paragraphs, in the order they are written
     * @throws IOException when the part is not well-formed or its bytes cannot be read
     */
    public static List<DocumentParagraph> headed(XMLStreamReader read) throws IOException {
        Heading heading = new Heading();
        try {
            while (read.hasNext()) {
                heading.read(read, read.next());
            }
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
        return heading.closed();
    }

    /*
     * The value of the attribute of the element the reader stands at that has the local name given,
     * whatever namespace the format writes it in.
     */
    private static Optional<String> value(XMLStreamReader read, String local) {
        return IntStream.range(0, read.getAttributeCount())
            .filter(index -> local.equals(read.getAttributeLocalName(index)))
            .mapToObj(read::getAttributeValue)
            .findFirst();
    }

    private static Optional<Integer> number(String written) {
        return Optional.of(written.strip()).filter(DIGITS.asMatchPredicate()).map(Integer::valueOf);
    }

    /*
     * A word-processed outline level counts from 0 for the first heading level, and its tenth level
     * is body text rather than a heading.
     */
    private static int level(int outline) {
        return outline < BODY ? outline + 1 : 0;
    }

    /**
     * Joins the pieces of text of a part the way the text of the part is joined.
     *
     * @param chunks the pieces, in the order they are written
     * @return the pieces holding any text, joined with a space
     */
    public static String joined(Collection<String> chunks) {
        return chunks.stream().filter(chunk -> !chunk.isBlank()).collect(Collectors.joining(SPACE));
    }

    /*
     * The name of the element that opens here, or nothing when what happens here is not an element
     * opening, because a reader standing anywhere else has no name to give.
     */
    private static String started(XMLStreamReader read) throws XMLStreamException {
        return read.next() == XMLStreamConstants.START_ELEMENT ? read.getLocalName() : NONE;
    }

    private static String run(XMLStreamReader read, String name) throws XMLStreamException {
        if (OFFICE_RUN.equals(name)) {
            return OfficeRun.text(read);
        }
        String ordinary = BREAK.contains(name) ? SPACE : NONE;
        return RUN.equals(name) ? read.getElementText() : ordinary;
    }

    private XMLStreamReader opened() throws IOException {
        try {
            return factory().createXMLStreamReader(new StringReader(this.written()));
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
    }

    /**
     * Opens a part for reading one event at a time straight from the bytes it is stored as, with the
     * same refusals as a part read whole.
     *
     * @param part the bytes of the part, in the encoding its declaration names
     * @return the reader, standing before the first event of the part
     * @throws XMLStreamException when the part cannot be opened as markup
     */
    public static XMLStreamReader streamed(InputStream part) throws XMLStreamException {
        return factory().createXMLStreamReader(part);
    }

    private static XMLInputFactory factory() {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        List.of(XMLInputFactory.SUPPORT_DTD, XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES)
            .forEach(property -> factory.setProperty(property, false));
        return factory;
    }

    /*
     * The paragraph being read, which takes the first style and the first outline level it names.
     */
    private static final class Building {

        private final List<String> text;

        private final AtomicReference<Optional<String>> style;

        private final AtomicReference<Optional<Integer>> outline;

        Building() {
            this.text = new ArrayList<>();
            this.style = new AtomicReference<>(Optional.empty());
            this.outline = new AtomicReference<>(Optional.empty());
        }

        /*
         * A piece holding nothing is not kept, so a part of many elements that hold no text costs no
         * more to read than the text it holds.
         */
        void add(String piece) {
            if (!piece.isEmpty()) {
                this.text.add(piece);
            }
        }

        void style(Optional<String> named) {
            this.style.updateAndGet(kept -> kept.or(() -> named));
        }

        void outline(Optional<Integer> named) {
            this.outline.updateAndGet(kept -> kept.or(() -> named));
        }

        DocumentParagraph closed() {
            String written = String.join(NONE, this.text);
            this.text.clear();
            return new DocumentParagraph(
                written, written, this.style.getAndSet(Optional.empty()), this.outline.getAndSet(Optional.empty())
            );
        }
    }

    /*
     * The paragraphs of an open-format part being read, set apart at every heading.
     */
    private static final class Heading {

        private final List<DocumentParagraph> paragraphs;

        private final Collection<String> chunks;

        private final List<String> name;

        private final AtomicReference<Optional<Integer>> level;

        private final AtomicInteger notes;

        Heading() {
            this.paragraphs = new ArrayList<>();
            this.chunks = new ArrayList<>();
            this.name = new ArrayList<>();
            this.level = new AtomicReference<>(Optional.empty());
            this.notes = new AtomicInteger();
        }

        void read(XMLStreamReader read, int event) {
            switch (event) {
                case XMLStreamConstants.CHARACTERS -> this.said(read.getText());
                case XMLStreamConstants.START_ELEMENT -> this.opened(read);
                case XMLStreamConstants.END_ELEMENT -> this.ended(read.getLocalName());
                default -> {
                    // No other event carries text or sets a heading apart.
                }
            }
        }

        /*
         * A piece of text belongs to the text of the paragraph, and to the name of a heading unless a
         * note it carries holds it.
         */
        private void said(String piece) {
            this.chunks.add(piece);
            if (this.notes.get() == 0) {
                this.name.add(piece);
            }
        }

        private void opened(XMLStreamReader read) {
            String element = read.getLocalName();
            if (HEADING.equals(element)) {
                this.set();
                this.level.set(Optional.of(value(read, LEVEL).flatMap(XmlText::number).orElse(1)));
            } else if (NOTE.equals(element)) {
                this.notes.incrementAndGet();
            } else if (SPACED.contains(element)) {
                this.said(SPACE);
            }
        }

        private void ended(String element) {
            if (HEADING.equals(element)) {
                this.set();
            } else if (NOTE.equals(element)) {
                this.notes.decrementAndGet();
            } else if (ENDED.contains(element)) {
                this.said(SPACE);
            }
        }

        /*
         * Closes the paragraph being read, and the next one is no heading until one opens.
         */
        private void set() {
            this.paragraphs.add(
                new DocumentParagraph(
                    String.join(NONE, this.chunks).strip(), String.join(NONE, this.name), Optional.empty(),
                    this.level.getAndSet(Optional.empty())
                )
            );
            this.chunks.clear();
            this.name.clear();
        }

        List<DocumentParagraph> closed() {
            this.set();
            return List.copyOf(this.paragraphs);
        }
    }
}
