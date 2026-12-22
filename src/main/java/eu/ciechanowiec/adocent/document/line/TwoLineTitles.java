package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The section titles of a document that are written on two lines, read as Asciidoctor reads them.
 *
 * <p>A title may stand on one line with a run of one character under it, as in {@code NAME} over
 * {@code ----}. The run is drawn with {@code =}, {@code -}, {@code ~}, {@code ^} or {@code +}, one for
 * each level from the document title down, and its length differs from the length of the title by at
 * most one character. The title holds a letter or a digit and doesn't open with a period. Asciidoctor
 * looks for such a pair before anything else wherever a block may begin among the sections: after a
 * blank line, a block attribute line or the end of a block, outside every delimited block. Everywhere
 * else the run under a line keeps its own meaning, so four hyphens under a line of a paragraph still
 * open a listing block, as do four hyphens under a block attribute line.
 *
 * <p>The readers that find the delimited blocks of the sources by their delimiters read the run under
 * such a title as part of the title, and the readers of headings read the line above it as a heading,
 * which keeps all of them in agreement with the parsed tree.
 *
 * @param source the expanded sources to read
 */
public record TwoLineTitles(DocumentSource source) {

    /*
     * The levels are asked for by every sweep over the lines of a document, several of them for each
     * source record it holds, and reading them sweeps the whole document.
     */
    private static final BoundedMemory<TwoLineTitles, Map<Integer, Integer>> READ = BoundedMemory.ofDocuments();

    /*
     * The characters an underline is drawn with, from the document title down.
     */
    private static final String LEVELS = "=-~^+";

    private static final Pattern TITLE = Pattern.compile("(?U)(?!\\.).*?\\p{Alnum}.*");

    private static final Pattern SINGLE_LINE_TITLE = Pattern.compile("(?:={1,6}|#{1,6})[ \\t]+\\S.*");

    private static final Pattern DOCUMENT_TITLE = Pattern.compile("[=#][ \\t]+\\S.*");

    private static final Pattern VERBATIM = Pattern.compile("([-.+/])\\1{3,}");

    private static final Pattern COMPOUND = Pattern.compile("={4,}|\\*{4,}|_{4,}|--|[|,:!]={3,}");

    private static final Pattern ATTRIBUTES = Pattern.compile(
        "(?U)\\[(?:|[\\w.#%{,\"'].*|\\[(?:|[\\p{IsAlphabetic}_:][\\w\\-:.]*(?:, *.+)?)])]"
    );

    private static final Pattern CARRIED = Pattern.compile(
        "(?U)\\.\\.?[^ \\t.].*|//(?:[^/].*)?|:!?\\w[^:]*:(?:[ \\t].*)?|(?:ifn?def|ifeval|endif)::\\S*\\[.*]"
    );

    private static final Pattern STANDALONE = Pattern.compile(
        "(?U)(?:={2,6}|#{2,6})[ \\t]+\\S.*|'{3,}|<<<|([-*_])( *)\\1\\2\\1|[\\w-]+::\\S*\\[.*]"
    );

    /*
     * The most by which the length of an underline may differ from the length of its title.
     */
    private static final int TOLERANCE = 1;

    private static final char DOCUMENT_LEVEL = '=';

    /**
     * Gives the level of every two-line section title.
     *
     * <p>The level is counted as the equals signs of the same title written on one line would count
     * it: one for the document title, which is underlined with {@code =}, and one more for each
     * character after it, down to five for {@code +}.
     *
     * @return the level of each title, under the one-based number of the line the title stands on,
     *         in the order the document writes them
     */
    public Map<Integer, Integer> levels() {
        return READ.recalled(this, TwoLineTitles::read);
    }

    private Map<Integer, Integer> read() {
        Map<Integer, Integer> found = new LinkedHashMap<>();
        TitleSweep reading = new TitleSweep("", List.of(), true);
        for (int number = 1; number <= this.source().count(); number += 1) {
            String line = this.written(number);
            String below = this.written(number + 1);
            boolean underline = found.containsKey(number - 1);
            boolean titled = !underline && reading.titles(line, below);
            if (titled) {
                found.put(number, LEVELS.indexOf(below.charAt(0)) + 1);
            }
            reading = reading.next(line, underline, titled);
        }
        return Collections.unmodifiableMap(found);
    }

    /**
     * Gives the lines that underline a two-line section title.
     *
     * @return the one-based numbers of the underlines
     */
    public Set<Integer> underlines() {
        return this.levels().keySet().stream().map(number -> number + 1).collect(Collectors.toUnmodifiableSet());
    }

    private String written(int number) {
        return number > this.source().count() ? "" : this.source().at(number).text().stripTrailing();
    }

    /*
     * Where the sweep stands: the delimiter of the verbatim block it is inside, if any, the delimiters
     * of the compound blocks around it, and whether a block may begin at the next line.
     */
    private record TitleSweep(String open, List<String> enclosing, boolean start) {

        private TitleSweep {
            enclosing = List.copyOf(enclosing);
        }

        @Override
        public List<String> enclosing() {
            return List.copyOf(this.enclosing);
        }

        boolean titles(String line, String below) {
            return this.outside() && heads(line) && underlined(line, below);
        }

        /*
         * An underline ends its title, after which a block may begin unless the title is the document
         * title, whose header goes on. A title line changes nothing until its underline is read.
         */
        TitleSweep next(String line, boolean underline, boolean titled) {
            if (underline) {
                return new TitleSweep("", List.of(), line.charAt(0) != DOCUMENT_LEVEL);
            }
            return titled ? this : this.past(line);
        }

        private TitleSweep past(String line) {
            String stripped = line.strip();
            return this.open().isEmpty() ? this.opened(line, stripped) : this.closed(stripped);
        }

        /*
         * Nothing inside a verbatim block delimits anything but the delimiter that opened the block.
         */
        private TitleSweep closed(String stripped) {
            return stripped.equals(this.open()) ? new TitleSweep("", this.enclosing(), true) : this;
        }

        private TitleSweep opened(String line, String stripped) {
            String verbatim = new CodeFence(stripped).closing()
                .orElse(VERBATIM.matcher(stripped).matches() ? stripped : "");
            if (!verbatim.isEmpty()) {
                return new TitleSweep(verbatim, this.enclosing(), false);
            }
            return COMPOUND.matcher(stripped).matches()
                ? new TitleSweep("", turned(this.enclosing(), stripped), true)
                : new TitleSweep("", this.enclosing(), this.startsAfter(line));
        }

        /*
         * A blank line and a block attribute line end the block before them. A line that the block after
         * it carries above itself, and a block written on one line, leave the place as they found it.
         * The document title opens the header, and any other line belongs to the block it is written in.
         */
        private boolean startsAfter(String line) {
            return line.isBlank() || ATTRIBUTES.matcher(line).matches() || this.keepsStart(line);
        }

        private boolean keepsStart(String line) {
            return this.start() && !DOCUMENT_TITLE.matcher(line).matches()
                && Stream.of(CARRIED, STANDALONE).anyMatch(pattern -> pattern.matcher(line).matches());
        }

        /*
         * A title is looked for only where a block may begin among the sections, which is never inside
         * a delimited block.
         */
        private boolean outside() {
            return this.start() && this.open().isEmpty() && this.enclosing().isEmpty();
        }

        /*
         * A line the block after it carries above itself, such as a block attribute line, is read before
         * any title, and so is a title written on one line.
         */
        private static boolean heads(String line) {
            return TITLE.matcher(line).matches() && Stream.of(SINGLE_LINE_TITLE, ATTRIBUTES, CARRIED)
                .noneMatch(pattern -> pattern.matcher(line).matches());
        }

        private static boolean underlined(String line, String below) {
            return !below.isEmpty() && LEVELS.indexOf(below.charAt(0)) >= 0
                && below.chars().allMatch(drawn -> drawn == below.charAt(0))
                && Math.abs(line.codePointCount(0, line.length()) - below.length()) <= TOLERANCE;
        }

        private static List<String> turned(List<String> enclosing, String delimiter) {
            List<String> turned = new ArrayList<>(enclosing);
            if (!turned.isEmpty() && turned.getLast().equals(delimiter)) {
                turned.removeLast();
            } else {
                turned.add(delimiter);
            }
            return List.copyOf(turned);
        }
    }
}
