package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.CarriedJson;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * The text of an archived text file in the form a quote is searched for in, with every line of the
 * file kept where it falls in that text.
 *
 * <p>The text is collapsed as the whole-file search collapses it: a run of whitespace becomes one
 * space and the whitespace at either end goes. What collapsing throws away is where each line began,
 * and that is what a locator naming a line needs, so the offset each line starts at in the collapsed
 * text is kept beside it. A line ends at a line feed, a carriage return directly before it belonging
 * to the same ending, which is how version control and the tools that show a file by its line numbers
 * count lines. A lone carriage return is not an ending. The last line needs no ending, and an ending
 * at the end of the file opens no further line. A byte order mark opening the file is not text of its
 * first line.
 *
 * <p>The pages of a page-described document are kept the same way, with the form feed the extractor
 * ends each page with as the ending, so the numbered parts below are pages there.
 *
 * @param collapsed the collapsed text
 * @param starts    for each line in order, the offset in the collapsed text the line starts at
 */
record SourceLines(String collapsed, List<Integer> starts) {

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final char BREAK = '\n';

    private static final char PAGE = '\f';

    private static final char BOM = 0xFEFF;

    private static final List<String> CONTAINERS = new CarriedJson("source-formats").parsed()
        .get("lineLocatorExclusions").valueStream().map(JsonNode::asString).toList();

    private static final String SPACE = " ";

    private static final String NOTHING = "";

    private static final int SHOWN = 3;

    SourceLines {
        starts = List.copyOf(starts);
    }

    /**
     * Reads the lines of a text.
     *
     * @param read the text as it was decoded from the file
     * @return the lines, collapsed
     */
    static SourceLines of(String read) {
        return split(!read.isEmpty() && read.charAt(0) == BOM ? read.substring(1) : read, BREAK);
    }

    /**
     * Reads the pages of the text a page-described document yields.
     *
     * <p>The extractor ends every page with a form feed, the last one included, and gives a page
     * holding no text as a form feed alone. So the pages are split out of the text the whole-file
     * search runs over as its lines are, with the form feed as the ending, and the text of a page is
     * exactly the stretch of that text it stands for.
     *
     * @param read the text the extractor gave
     * @return the pages, collapsed
     */
    static SourceLines paged(String read) {
        return split(read, PAGE);
    }

    /**
     * Reads the numbered parts of a text that a given character ends.
     *
     * @param written the text to split
     * @param ending  the character that ends every part but the last
     * @return the parts, collapsed as the whole-file search collapses the text
     */
    static SourceLines split(String written, char ending) {
        String text = SuperscriptText.comparable(written);
        Matcher runs = RUN.matcher(text);
        StringBuilder collapsed = new StringBuilder(text.length());
        List<Integer> starts = new ArrayList<>(List.of(0));
        int copied = 0;
        while (runs.find()) {
            collapsed.append(text, copied, runs.start()).append(separator(runs, text));
            starts.addAll(Collections.nCopies(breaks(runs.group(), ending), collapsed.length()));
            copied = runs.end();
        }
        collapsed.append(text, copied, text.length());
        boolean ended = !text.isEmpty() && text.charAt(text.length() - 1) == ending;
        return new SourceLines(collapsed.toString(), ended ? starts.subList(0, starts.size() - 1) : starts);
    }

    /*
     * A run between two stretches of text stands for one space, and a run at either end of the text
     * stands for nothing, as the whole-file search strips it.
     */
    private static String separator(MatchResult run, CharSequence text) {
        return run.start() > 0 && run.end() < text.length() ? SPACE : NOTHING;
    }

    private static int breaks(CharSequence run, char ending) {
        return Math.toIntExact(run.chars().filter(character -> character == ending).count());
    }

    /**
     * Says whether a file is read by its lines.
     *
     * <p>Only a single file read as it is written has lines a locator can name. A file of any kind
     * a reader takes text out of has none, and neither has an archive of several files, whose
     * lines are the lines of its members laid end to end: a line number counted through it names
     * no line of any file inside it.
     *
     * @param file the archived file
     * @return whether its lines are read
     */
    static boolean numbered(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return ArchiveKind.of(file) == ArchiveKind.PLAIN && CONTAINERS.stream().noneMatch(name::endsWith);
    }

    /**
     * Gives how many lines the text has.
     *
     * @return the number of lines
     */
    int count() {
        return this.starts().size();
    }

    /**
     * Says whether an occurrence of a quote lies wholly within the lines an address names.
     *
     * @param quote   the quote, collapsed as the text is
     * @param address an address within the lines of the text
     * @return whether the named lines carry the quote
     */
    boolean carries(String quote, LineAddress address) {
        int end = address.last() < this.count() ? this.starts().get(address.last()) : this.collapsed().length();
        return this.collapsed().substring(this.starts().get(address.first() - 1), end).contains(quote);
    }

    /**
     * Gives the lines the first occurrences of a quote stand on, one occurrence for each line they
     * start on, as many as a message can name.
     *
     * @param quote the quote, collapsed as the text is
     * @return the first and last line of each occurrence, in the order they occur
     */
    List<LineAddress> occurrences(String quote) {
        List<LineAddress> found = new ArrayList<>();
        int index = quote.isEmpty() ? -1 : this.collapsed().indexOf(quote);
        while (index >= 0 && found.size() < SHOWN) {
            int line = this.line(index);
            found.add(new LineAddress(line, this.line(index + quote.length() - 1)));
            index = this.after(line).map(start -> this.collapsed().indexOf(quote, start)).orElse(-1);
        }
        return List.copyOf(found);
    }

    /**
     * Gives every distinct span of lines an occurrence of a quote stands on.
     *
     * @param quote the quote, collapsed as the text is
     * @return the first and last line of each occurrence, each span once, in the order they occur
     */
    Set<LineAddress> spans(String quote) {
        Set<LineAddress> found = new LinkedHashSet<>();
        int index = quote.isEmpty() ? -1 : this.collapsed().indexOf(quote);
        while (index >= 0) {
            found.add(new LineAddress(this.line(index), this.line(index + quote.length() - 1)));
            index = this.collapsed().indexOf(quote, index + 1);
        }
        return Collections.unmodifiableSet(found);
    }

    /**
     * Gives the collapsed text of one line.
     *
     * @param number the one-based number of a line of the text
     * @return the text of the line, with the space that separates it from the next one
     */
    String text(int number) {
        return this.collapsed().substring(
            this.starts().get(number - 1), this.after(number).orElse(
                this.collapsed().length()
            )
        );
    }

    /*
     * The offset the line after a given one starts at, when there is such a line.
     */
    private Optional<Integer> after(int line) {
        return line < this.count() ? Optional.of(this.starts().get(line)) : Optional.empty();
    }

    /*
     * The one-based number of the line a character of the collapsed text belongs to: the last line
     * starting at or before it, since a line holding nothing starts where the next one does.
     */
    private int line(int offset) {
        int low = 0;
        int high = this.count() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (this.starts().get(middle) <= offset) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low + 1;
    }
}
