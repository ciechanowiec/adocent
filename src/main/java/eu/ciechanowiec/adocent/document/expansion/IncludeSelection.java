package eu.ciechanowiec.adocent.document.expansion;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Which lines of an included file the directive including it asks for.
 *
 * <p>An include directive carries an attribute list, and that list decides what the document holds.
 * {@code tag}, {@code tags} and {@code lines} each name a part of the file and leave the rest out, so
 * a run that reads the list and then ignores it checks text the document does not contain. That text
 * sits at real line numbers in a real file, which is what makes the findings raised over it look
 * legitimate, and it is why the list is honored here rather than discarded.
 *
 * <p>The list is a closed grammar. An attribute that changes which lines are taken is honored, and so
 * is the level offset, which changes what the taken lines are: a title opening an included chapter
 * is a section of the including document only once its level is shifted. An attribute that changes
 * only how the taken lines are rendered is accepted and ignored, and anything else is refused where
 * the directive was written. Refusing is the point: silently taking the whole
 * file for a selector adocent cannot honor is the failure this type exists to prevent, and an author
 * told that a selector is unsupported can rewrite the directive, while an author shown findings
 * against text that is not in the document has nothing to go on.
 *
 * @param attributes the attribute list of the directive, in the order it was written
 */
record IncludeSelection(Map<String, String> attributes) {

    static final String LEVEL_OFFSET = "leveloffset";

    private static final String TAG = "tag";

    private static final String TAGS = "tags";

    private static final String LINES = "lines";

    /*
     * What only changes how the taken lines read: their indentation, the encoding they are read in,
     * and the options the renderer is given. None of them decides which lines the document holds or
     * which sections they open.
     */
    private static final Set<String> RENDERING = Set.of("indent", "encoding", "opts");

    /*
     * What decides which lines the document holds, and so what the rest of this type reads.
     */
    private static final Set<String> SELECTING = Set.of(TAG, TAGS, LINES);

    private static final Pattern RANGE = Pattern.compile("(\\d+)(?:\\.\\.(-1|\\d+))?");

    private static final String NEGATION = "!";

    private static final String WILDCARD = "*";

    private static final String BRACE = "{";

    private static final String SEPARATORS = "[,;]";

    /*
     * The characters a value may be quoted with, either of which encloses a value the same way.
     */
    private static final String QUOTES = "\"'";

    private static final char COMMA = ',';

    /*
     * What is written where one piece of the list ends and the next begins, once the quotes have been
     * taken off. It is a character no attribute list holds, which is what keeps a comma standing
     * inside quotes from being read as the comma that ends a piece.
     */
    private static final String BETWEEN = Character.toString(0);

    private static final String UNSUPPORTED = "is asked for with the unsupported include %s %s";

    private static final int LAST = -1;

    /**
     * Copies the attribute list so that the selection answers from the list it was given.
     */
    IncludeSelection {
        attributes = Map.copyOf(attributes);
    }

    @Override
    public Map<String, String> attributes() {
        return Map.copyOf(this.attributes);
    }

    /**
     * Reads the attribute list of one directive.
     *
     * @param written the text between the brackets of the directive, which is empty when there is none
     * @return the selection the list asks for
     */
    static IncludeSelection of(String written) {
        return new IncludeSelection(
            pieces(written).stream().collect(
                Collectors.toUnmodifiableMap(
                    IncludeSelection::named, IncludeSelection::valued, (_, last) -> last
                )
            )
        );
    }

    /*
     * An attribute is written as a name, an equals sign and a value, and an attribute carrying no
     * value is written as the name alone. Reading a name-only attribute as a value would leave it
     * standing for the attribute written before it rather than for itself.
     */
    private static String named(String piece) {
        int assignment = piece.indexOf('=');
        return assignment < 0 ? piece : piece.substring(0, assignment).strip();
    }

    /*
     * A value is read as Asciidoctor reads it: the whitespace around it is not part of it, and a value
     * enclosed in quotes is what the quotes enclose, whitespace inside them included.
     */
    private static String valued(String piece) {
        int assignment = piece.indexOf('=');
        String value = assignment < 0 ? "" : piece.substring(assignment + 1).strip();
        return enclosed(value) ? value.substring(1, value.length() - 1) : value;
    }

    private static boolean enclosed(String value) {
        return value.length() > 1 && QUOTES.indexOf(value.charAt(0)) >= 0
            && value.charAt(value.length() - 1) == value.charAt(0);
    }

    /**
     * Says what the directive asks for that adocent cannot honor, when it asks for anything.
     *
     * @return the clause naming what is unsupported, or an empty result when the whole list is
     *         honored or harmlessly ignored
     */
    Optional<String> unsupported() {
        return this.attributes().keySet().stream()
            .filter(name -> !RENDERING.contains(name) && !SELECTING.contains(name) && !LEVEL_OFFSET.equals(name))
            .findFirst()
            .map(name -> UNSUPPORTED.formatted("attribute", name))
            .or(this::unsupportedSelector);
    }

    /**
     * Gives the numbers of the lines the document takes from the file.
     *
     * @param texts every line of the included file, in the order it was written
     * @return the one-based numbers of the taken lines, in ascending order
     */
    List<Integer> numbers(List<String> texts) {
        return this.reading(texts).numbers();
    }

    /**
     * Reads the file the way Asciidoctor reads it for this directive.
     *
     * <p>A line range takes its lines and raises nothing, since Asciidoctor raises nothing about a
     * range, and neither does a directive naming no tag. A tag selection takes the lines of the named
     * tags and complains about each named tag the file never opens, leaves open or closes without a
     * matching opening, as Asciidoctor does.
     *
     * @param texts every line of the included file, in the order it was written
     * @return the taken lines and what the file answered wrongly to the named tags
     */
    TagReading reading(List<String> texts) {
        String ranges = this.attributes().getOrDefault(LINES, "");
        List<String> wanted = this.wanted();
        if (!ranges.isEmpty()) {
            return new TagReading(ranged(ranges, texts.size()), List.of());
        }
        return wanted.isEmpty()
            ? new TagReading(IntStream.rangeClosed(1, texts.size()).boxed().toList(), List.of())
            : new TagWalk(wanted).read(texts);
    }

    /*
     * A selector adocent reads but cannot honor. The names a tag selection may hold are plain names
     * only: the wildcards and the leading negation of AsciiDoc select by a rule rather than by a
     * name, and a run that read them as names would take the wrong lines while looking as though it
     * had understood the directive. A name holding a brace may hold an attribute reference, which
     * Asciidoctor replaces before it reads the name, so it is refused rather than looked for as
     * written. An empty name written between two separators is refused too, where Asciidoctor would
     * pass over it. An empty attribute names no tag and takes the whole file, as it does in
     * Asciidoctor. Any other name is a plain name, even one no marker can carry, and a name the file
     * does not declare is then complained about by the reading rather than refused.
     */
    private Optional<String> unsupportedSelector() {
        return this.wanted().stream()
            .filter(IncludeSelection::ruled)
            .findFirst()
            .map(piece -> UNSUPPORTED.formatted(TAG, piece))
            .or(this::rangeSelector);
    }

    private Optional<String> rangeSelector() {
        return Optional.ofNullable(this.attributes().get(LINES))
            .stream()
            .flatMap(written -> Arrays.stream(written.split(SEPARATORS)))
            .map(String::strip)
            .filter(piece -> !RANGE.matcher(piece).matches())
            .findFirst()
            .map(piece -> UNSUPPORTED.formatted("line range", piece));
    }

    private static boolean ruled(String piece) {
        return piece.isEmpty() || piece.startsWith(NEGATION) || piece.contains(WILDCARD) || piece.contains(BRACE);
    }

    /*
     * The names the directive selects by, read as Asciidoctor reads them. A tag attribute holds one
     * name whatever it is written with, and takes precedence over a tags attribute, and an empty one
     * names nothing. A tags attribute holds a list.
     */
    private List<String> wanted() {
        return Optional.ofNullable(this.attributes().get(TAG))
            .map(name -> name.isEmpty() ? List.<String>of() : List.of(name))
            .or(() -> Optional.ofNullable(this.attributes().get(TAGS)).map(IncludeSelection::tagNames))
            .orElse(List.of());
    }

    /*
     * The names a tags attribute holds, split as Asciidoctor splits them: at every comma when the
     * value holds one and at every semicolon otherwise, with no whitespace taken off, so that a name
     * written after a comma and a space is the name Asciidoctor looks for rather than a tidier one.
     */
    private static List<String> tagNames(String written) {
        String separator = written.contains(String.valueOf(COMMA)) ? String.valueOf(COMMA) : ";";
        return written.isEmpty() ? List.of() : List.of(written.split(Pattern.quote(separator)));
    }

    private static List<Integer> ranged(String ranges, int count) {
        List<int[]> asked = Arrays.stream(ranges.split(SEPARATORS))
            .map(String::strip)
            .map(RANGE::matcher)
            .filter(Matcher::matches)
            .map(IncludeSelection::bounds)
            .toList();
        return IntStream.rangeClosed(1, count)
            .filter(number -> asked.stream().anyMatch(bound -> holds(bound, number, count)))
            .boxed()
            .toList();
    }

    /*
     * A range is written as one number or as two around a pair of dots, and the upper bound may be
     * given as -1 to mean the end of the file. A single number is the range holding only itself.
     */
    private static int[] bounds(Matcher range) {
        int start = Integer.parseInt(range.group(1));
        return new int[] {start, Optional.ofNullable(range.group(2)).map(Integer::parseInt).orElse(start)};
    }

    private static boolean holds(int[] bound, int number, int count) {
        return number >= bound[0] && number <= (bound[1] == LAST ? count : bound[1]);
    }

    /*
     * The pieces of an attribute list, split at the commas that stand outside quotes. Quoting is what
     * lets a value hold a comma of its own, as tags="a,b" does. The quotes stay in the piece, and the
     * value they enclose is taken out of them when the piece is read.
     */
    private static List<String> pieces(String written) {
        StringBuilder read = new StringBuilder();
        char quote = 0;
        for (int index = 0; index < written.length(); index += 1) {
            char each = written.charAt(index);
            char turned = quoting(quote, each);
            read.append(carried(quote, each));
            quote = turned;
        }
        return Arrays.stream(read.toString().split(BETWEEN))
            .map(String::strip)
            .filter(found -> !found.isEmpty())
            .toList();
    }

    /*
     * What one character of the list contributes to the pieces: the end of a piece when it is a comma
     * standing outside quotes, and otherwise the character as it was written.
     */
    private static String carried(char quote, char each) {
        return quote == 0 && each == COMMA ? BETWEEN : String.valueOf(each);
    }

    /*
     * The quote the reading stands inside once a character has been read: none when the character is
     * the one closing the quote it stands in, the character itself when it opens a quote, and whatever
     * it already stood inside otherwise.
     */
    private static char quoting(char quote, char each) {
        if (quote != 0) {
            return each == quote ? 0 : quote;
        }
        return QUOTES.indexOf(each) < 0 ? 0 : each;
    }
}
