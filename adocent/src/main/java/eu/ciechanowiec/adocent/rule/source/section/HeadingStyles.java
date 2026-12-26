package eu.ciechanowiec.adocent.rule.source.section;

import eu.ciechanowiec.adocent.rule.source.markup.XmlText;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * The paragraph styles of a word-processed document that make a paragraph a heading, and at which
 * level.
 *
 * <p>A paragraph is a heading when its style gives it an outline level, which a style may give itself
 * or take from the style it is based on. The built-in heading styles carry their level in their name
 * as well, {@code heading 1} to {@code heading 9}, whatever language the program shows them in, so a
 * style named so is a heading of that level even when it writes no outline level. An outline level
 * counts from 0 for the first heading level, and its tenth level is body text.
 *
 * @param levels the heading level, counted from 1, of every paragraph style that makes a heading, by
 *               the identifier paragraphs name the style by
 */
public record HeadingStyles(Map<String, Integer> levels) {

    private static final String STYLE = "style";

    private static final String NAME = "name";

    private static final String BASED = "basedOn";

    private static final String OUTLINE = "outlineLvl";

    private static final String VALUE = "val";

    private static final String TYPE = "type";

    private static final String IDENTIFIER = "styleId";

    private static final String PARAGRAPH = "paragraph";

    private static final Pattern BUILT_IN = Pattern.compile("heading ([1-9])");

    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    private static final int BODY = 9;

    public HeadingStyles {
        levels = Map.copyOf(levels);
    }

    /**
     * Gives the styles of a document that defines none.
     *
     * @return no heading styles
     */
    public static HeadingStyles none() {
        return new HeadingStyles(Map.of());
    }

    /**
     * Reads the paragraph styles a styles part defines.
     *
     * @param part the styles part, as it is stored
     * @return the styles that make headings
     * @throws XMLStreamException when the part is not well-formed
     */
    public static HeadingStyles read(InputStream part) throws XMLStreamException {
        Map<String, Style> styles = new HashMap<>();
        XMLStreamReader read = XmlText.streamed(part);
        while (read.hasNext()) {
            if (read.next() == XMLStreamConstants.START_ELEMENT && STYLE.equals(read.getLocalName())) {
                styled(read, styles);
            }
        }
        Map<String, Integer> levels = new HashMap<>();
        styles.keySet().forEach(identifier -> levels.put(identifier, resolved(styles, identifier)));
        levels.values().removeIf(level -> level < 1);
        return new HeadingStyles(levels);
    }

    /**
     * Gives the heading level a paragraph style makes a paragraph.
     *
     * @param identifier the identifier the paragraph names its style by
     * @return the level counted from 1, or nothing when the style makes no heading
     */
    Optional<Integer> level(String identifier) {
        return Optional.ofNullable(this.levels().get(identifier));
    }

    /*
     * Reads one style element, keeping it only when it is a paragraph style with an identifier. The
     * first name, base and outline level a style writes are its own.
     */
    private static void styled(XMLStreamReader read, Map<String, Style> styles) throws XMLStreamException {
        boolean paragraph = value(read, TYPE).filter(PARAGRAPH::equals).isPresent();
        Optional<String> identifier = value(read, IDENTIFIER).filter(_ -> paragraph);
        Map<String, String> written = new HashMap<>();
        int depth = 1;
        while (depth > 0) {
            int event = read.next();
            depth += depth(event);
            if (event == XMLStreamConstants.START_ELEMENT) {
                String element = read.getLocalName();
                value(read, VALUE).ifPresent(found -> written.putIfAbsent(element, found));
            }
        }
        Style style = new Style(
            Optional.ofNullable(written.get(NAME)), Optional.ofNullable(written.get(BASED)),
            Optional.ofNullable(written.get(OUTLINE))
        );
        identifier.ifPresent(named -> styles.putIfAbsent(named, style));
    }

    private static int depth(int event) {
        if (event == XMLStreamConstants.START_ELEMENT) {
            return 1;
        }
        return event == XMLStreamConstants.END_ELEMENT ? -1 : 0;
    }

    private static Optional<String> value(XMLStreamReader read, String local) {
        return IntStream.range(0, read.getAttributeCount())
            .filter(index -> local.equals(read.getAttributeLocalName(index)))
            .mapToObj(read::getAttributeValue)
            .findFirst();
    }

    /*
     * The level a style gives, its own or the one of the styles it is based on, followed until one
     * gives a level or the chain ends or turns back on itself: 0 for body text and for no level.
     */
    private static int resolved(Map<String, Style> styles, String identifier) {
        Set<String> visited = new HashSet<>();
        Optional<String> next = Optional.of(identifier);
        while (next.isPresent() && visited.add(next.orElseThrow())) {
            Optional<Style> style = next.map(styles::get);
            Optional<Integer> level = style.flatMap(Style::level);
            if (level.isPresent()) {
                return level.orElseThrow();
            }
            next = style.flatMap(Style::based);
        }
        return 0;
    }

    /*
     * What one paragraph style says about the level of its paragraphs.
     */
    private record Style(Optional<String> name, Optional<String> based, Optional<String> outline) {

        /*
         * The level the style gives itself: 0 for body text, and nothing when it gives none.
         */
        Optional<Integer> level() {
            Optional<Integer> written = this.outline()
                .map(String::strip)
                .filter(DIGIT.asMatchPredicate())
                .map(Integer::valueOf)
                .map(found -> found < BODY ? found + 1 : 0);
            return written.or(
                () -> this.name()
                    .map(named -> BUILT_IN.matcher(named.strip().toLowerCase(Locale.ROOT)))
                    .filter(Matcher::matches)
                    .map(matched -> Integer.valueOf(matched.group(1)))
            );
        }
    }
}
