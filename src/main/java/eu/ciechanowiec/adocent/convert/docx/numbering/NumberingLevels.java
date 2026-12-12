package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Where every level of every numbering of a converted DOCX lays its items out.
 *
 * <p>A paragraph of a list says which numbering and which level it belongs to and nothing about where
 * it sits, so the only place the columns of it are written down is the numbering itself. Reading them
 * once, after the numbering has been corrected, is what lets a drawing and a continuation line be
 * measured against the item they belong under.
 *
 * @param byNumber the levels of each numbering, by the name a paragraph calls that numbering
 */
public record NumberingLevels(Map<String, List<NumberingLevel>> byNumber) {

    private static final Pattern ABSTRACTS = Pattern.compile(
        "<w:abstractNum w:abstractNumId=\"(\\d+)\">(.*?)</w:abstractNum>", Pattern.DOTALL
    );

    private static final Pattern LEVELS = Pattern.compile(
        "<w:lvl w:ilvl=\"(\\d+)\">(.*?)</w:lvl>", Pattern.DOTALL
    );

    private static final Pattern NUMBERS = Pattern.compile(
        "<w:num w:numId=\"(\\d+)\">(.*?)</w:num>", Pattern.DOTALL
    );

    private static final Pattern ABSTRACT = Pattern.compile("<w:abstractNumId w:val=\"(\\d+)\"\\s*/>");

    private static final Pattern LEFT = Pattern.compile("(?U)<w:ind\\b[^/>]*\\bw:left=\"(\\d+)\"");

    private static final Pattern HANGING = Pattern.compile("(?U)<w:ind\\b[^/>]*\\bw:hanging=\"(\\d+)\"");

    private static final NumberingLevel NOWHERE = new NumberingLevel(0, 0);

    /**
     * Copies the levels, so that what is read here cannot be written from elsewhere.
     *
     * @param byNumber the levels of each numbering
     */
    public NumberingLevels {
        byNumber = Map.copyOf(byNumber);
    }

    /**
     * Reads where every numbering of one document lays its items out.
     *
     * @param numbering the numbering of the document, as it stands after being corrected
     * @return the levels it defines
     */
    public static NumberingLevels in(String numbering) {
        Map<String, List<NumberingLevel>> defined = ABSTRACTS.matcher(numbering)
            .results()
            .collect(
                Collectors.toMap(shape -> shape.group(1), shape -> levels(shape.group(2)), (_, last) -> last)
            );
        return new NumberingLevels(
            NUMBERS.matcher(numbering)
                .results()
                .flatMap(number -> shaped(number, defined))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (_, last) -> last))
        );
    }

    /*
     * What one numbering is called and where the shape it points at lays its items out, which is
     * nothing at all where the numbering points at no shape of its own.
     */
    private static Stream<Map.Entry<String, List<NumberingLevel>>> shaped(
        MatchResult number, Map<String, List<NumberingLevel>> defined
    ) {
        return ABSTRACT.matcher(number.group(2))
            .results()
            .findFirst()
            .map(shape -> Map.entry(number.group(1), defined.getOrDefault(shape.group(1), List.of())))
            .stream();
    }

    /*
     * The list of levels read so far, long enough to be told about the level at the given depth, with
     * every depth the shape says nothing about laid out nowhere.
     */
    private static void grown(List<NumberingLevel> read, int depth) {
        while (read.size() <= depth) {
            read.add(NOWHERE);
        }
    }

    private static List<NumberingLevel> levels(String shape) {
        List<NumberingLevel> read = new ArrayList<>();
        Matcher levels = LEVELS.matcher(shape);
        while (levels.find()) {
            int depth = Integer.parseInt(levels.group(1));
            grown(read, depth);
            read.set(depth, new NumberingLevel(value(LEFT, levels.group(2)), value(HANGING, levels.group(2))));
        }
        return List.copyOf(read);
    }

    private static int value(Pattern property, String level) {
        Matcher declared = property.matcher(level);
        return declared.find() ? Integer.parseInt(declared.group(1)) : 0;
    }

    /**
     * Reads where one level of one numbering lays its items out.
     *
     * @param number the numbering a paragraph names
     * @param level  the level a paragraph names
     * @return the columns of that level, or nothing where the numbering defines no such level
     */
    Optional<NumberingLevel> at(String number, int level) {
        List<NumberingLevel> defined = this.byNumber().getOrDefault(number, List.of());
        return level < defined.size() ? Optional.of(defined.get(level)) : Optional.empty();
    }

    /**
     * Reads how far in one paragraph stands.
     *
     * <p>A paragraph that says so itself is taken at its word. One that says nothing but which list
     * it belongs to is measured by that list, and one that says neither stands at the margin.
     *
     * @param paragraph the paragraph to measure
     * @return the column its text stands at
     */
    public int indentOf(String paragraph) {
        Optional<String> properties = ParagraphProperties.in(paragraph);
        Matcher direct = LEFT.matcher(properties.orElse(""));
        if (direct.find()) {
            return Integer.parseInt(direct.group(1));
        }
        return ListReference.in(paragraph)
            .flatMap(listed -> this.at(listed.number(), listed.level()))
            .map(NumberingLevel::left)
            .orElse(0);
    }
}
