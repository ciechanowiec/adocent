package eu.ciechanowiec.adocent.document;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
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
 * legitimate, and it is why the list is honoured here rather than discarded.
 *
 * <p>The list is a closed grammar. An attribute that changes which lines are taken is honoured, an
 * attribute that changes only how the taken lines are rendered is accepted and ignored, and anything
 * else is refused where the directive was written. Refusing is the point: silently taking the whole
 * file for a selector adocent cannot honour is the failure this type exists to prevent, and an author
 * told that a selector is unsupported can rewrite the directive, while an author shown findings
 * against text that is not in the document has nothing to go on.
 *
 * @param attributes the attribute list of the directive, in the order it was written
 */
record IncludeSelection(Map<String, String> attributes) {

    private static final String TAG = "tag";

    private static final String TAGS = "tags";

    private static final String LINES = "lines";

    /*
     * What only changes how the taken lines read: their heading depth, their indentation, the
     * encoding they are read in, and the options the renderer is given. None of them decides which
     * lines the document holds, which is the whole of what this type answers.
     */
    private static final Set<String> RENDERING = Set.of("leveloffset", "indent", "encoding", "opts");

    /*
     * What decides which lines the document holds, and so what the rest of this type reads.
     */
    private static final Set<String> SELECTING = Set.of(TAG, TAGS, LINES);

    private static final Pattern MARKER = Pattern.compile("(tag|end)::([A-Za-z0-9_.-]+)\\[]");

    private static final Pattern RANGE = Pattern.compile("(\\d+)(?:\\.\\.(-1|\\d+))?");

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.-]+");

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

    private static String valued(String piece) {
        int assignment = piece.indexOf('=');
        return assignment < 0 ? "" : piece.substring(assignment + 1).strip();
    }

    /**
     * Says what the directive asks for that adocent cannot honour, when it asks for anything.
     *
     * @return the clause naming what is unsupported, or an empty result when the whole list is
     *         honoured or harmlessly ignored
     */
    Optional<String> unsupported() {
        return this.attributes().keySet().stream()
            .filter(name -> !RENDERING.contains(name) && !SELECTING.contains(name))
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
        String ranges = this.attributes().getOrDefault(LINES, "");
        Set<String> wanted = this.wanted();
        if (!ranges.isEmpty()) {
            return ranged(ranges, texts.size());
        }
        return wanted.isEmpty() ? IntStream.rangeClosed(1, texts.size()).boxed().toList() : tagged(texts, wanted);
    }

    /*
     * A selector adocent reads but cannot honour. The names a tag selection may hold are plain names
     * only: the wildcards and the leading negation of AsciiDoc select by a rule rather than by a
     * name, and a run that read them as names would take the wrong lines while looking as though it
     * had understood the directive.
     */
    private Optional<String> unsupportedSelector() {
        return this.selector(TAG, NAME).or(() -> this.selector(TAGS, NAME)).or(() -> this.selector(LINES, RANGE));
    }

    private Optional<String> selector(String name, Pattern allowed) {
        return Optional.ofNullable(this.attributes().get(name))
            .stream()
            .flatMap(written -> Arrays.stream(written.split(SEPARATORS)))
            .map(String::strip)
            .filter(piece -> !allowed.matcher(piece).matches())
            .findFirst()
            .map(piece -> UNSUPPORTED.formatted(LINES.equals(name) ? "line range" : TAG, piece));
    }

    private Set<String> wanted() {
        return Arrays.stream(
            this.attributes().getOrDefault(TAG, this.attributes().getOrDefault(TAGS, "")).split(SEPARATORS)
        ).map(String::strip).filter(name -> !name.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    /*
     * The lines inside a wanted region, and none of the markers themselves. A marker line is never
     * part of the document even when the region it opens is wanted, and regions nest, so what decides
     * a line is whether any region still open around it was asked for.
     */
    private static List<Integer> tagged(List<String> texts, Set<String> wanted) {
        List<Integer> taken = new ArrayList<>();
        Deque<String> open = new ArrayDeque<>();
        for (int index = 0; index < texts.size(); index += 1) {
            Matcher marker = MARKER.matcher(texts.get(index));
            if (marker.find()) {
                mark(open, marker.group(1), marker.group(2));
            } else if (open.stream().anyMatch(wanted::contains)) {
                taken.add(index + 1);
            }
        }
        return List.copyOf(taken);
    }

    private static void mark(Deque<String> open, String kind, String name) {
        if (TAG.equals(kind)) {
            open.push(name);
        } else {
            open.remove(name);
        }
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
     * lets a value hold a comma of its own, as tags="a,b" does, so the quotes are read here and taken
     * off rather than being left for each reader of a value to strip.
     */
    private static List<String> pieces(String written) {
        StringBuilder read = new StringBuilder();
        char quote = 0;
        for (int index = 0; index < written.length(); index += 1) {
            char each = written.charAt(index);
            char turned = quoting(quote, each);
            read.append(carried(quote, turned, each));
            quote = turned;
        }
        return Arrays.stream(read.toString().split(BETWEEN))
            .map(String::strip)
            .filter(found -> !found.isEmpty())
            .toList();
    }

    /*
     * What one character of the list contributes to the pieces: nothing when it is the quoting itself,
     * the end of a piece when it is a comma standing outside quotes, and otherwise the character as it
     * was written.
     */
    private static String carried(char quote, char turned, char each) {
        if (turned != quote) {
            return "";
        }
        return turned == 0 && each == COMMA ? BETWEEN : String.valueOf(each);
    }

    /*
     * The quote the reading stands inside once a character has been read: none when the character is
     * the one closing the quote it stands in, the character itself when it opens a quote, and whatever
     * it already stood inside otherwise. A character that changes the answer is the quoting itself and
     * is therefore no part of the value, which is what tells it apart from every other character.
     */
    private static char quoting(char quote, char each) {
        if (quote != 0) {
            return each == quote ? 0 : quote;
        }
        return QUOTES.indexOf(each) < 0 ? 0 : each;
    }
}
