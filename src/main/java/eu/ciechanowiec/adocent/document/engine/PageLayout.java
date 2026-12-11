package eu.ciechanowiec.adocent.document.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/*
 * One pass over the expanded sources, adding up how tall each block is once laid out.
 *
 * The heights are in points and follow the bundled PDF theme, which sets body text at 10.5 points on
 * an A4 page with about 757 points of room below the header. The pass reads the sources the way the
 * converter lays them out rather than the way the parser models them, because a listing, a table
 * row or the border of an example block takes room on a page whether or not it holds prose. What
 * the theme leaves unstated, such as the space an example block's border takes, was fitted against
 * documents converted with that theme.
 */
final class PageLayout {

    private static final double PAGE = 757;

    private static final double LINE = 12.1;

    private static final double CHARACTERS_PER_LINE = 95;

    private static final double ITEM_CHARACTERS_PER_LINE = CHARACTERS_PER_LINE * 0.93;

    private static final double PARAGRAPH_GAP = 12;

    private static final double ITEM_GAP = 4;

    private static final double HEADING = 40;

    private static final int CODE_CHARACTERS_PER_LINE = 85;

    private static final double CODE_LINE = 13.5;

    private static final double CODE_PADDING = 24;

    private static final double TABLE_CHARACTERS_PER_LINE = 90;

    private static final double NARROWEST_CELL = 8;

    private static final double ROW_PADDING = 8;

    private static final double TABLE_PADDING = 24;

    private static final double EXAMPLE_PADDING = 48;

    private static final double BLOCK_TITLE = 20;

    private static final double FIELD = 14;

    private static final double FIELD_CHARACTERS_PER_LINE = 110;

    private static final double FIELD_LINE = 8.5;

    private static final double SPREAD = 1.05;

    private static final double CONTENTS_PAGES = 1.5;

    private static final int COLUMN_SEARCH = 4;

    private static final Pattern COMMENT_LINE = Pattern.compile("^//(?!//)");

    private static final Pattern COMMENT_BLOCK = Pattern.compile("^////");

    private static final Pattern VERBATIM = Pattern.compile("^(?:----|\\.\\.\\.\\.|````)$");

    private static final Pattern TABLE = Pattern.compile("^\\|===");

    private static final Pattern EXAMPLE = Pattern.compile("^====+$");

    private static final Pattern BLOCK_TITLED = Pattern.compile("^\\.[A-Z]");

    private static final Pattern FIELD_ENTRY = Pattern.compile("^(?!image|include)[^\\s:][^:]*::(?:\\s+(.*))?$");

    private static final Pattern HEADING_LINE = Pattern.compile("^=+ ");

    private static final Pattern BLANK = Pattern.compile("^\\s*$");

    private static final Pattern MARKUP = Pattern.compile(
        "(?U)^(?:\\[.*]|\\.[A-Za-z].*|:[\\w-]+:.*|ifdef|endif|image::|include::|<<<)"
    );

    private static final Pattern LIST_MARKER = Pattern.compile("^\\s*(?:[*\\-]+|\\.+|\\d+\\.)\\s");

    private static final Pattern CONTENTS_ATTRIBUTE = Pattern.compile("^:toc");

    private static final Pattern TITLE_PAGE = Pattern.compile("^:(?:title-page|doctype: book)");

    private static final Pattern COLUMNS = Pattern.compile("cols=\"([^\"]*)\"");

    private static final Pattern COLUMN_REPEAT = Pattern.compile("^\\s*(\\d+)\\*");

    private static final Pattern CELL_SEPARATOR = Pattern.compile("(?:^|\\s)[a-z0-9.+*^<>]*\\|");

    private final List<String> lines;

    private final List<String> paragraph;

    private final List<Double> heights;

    private final Set<Front> front;

    private final List<Map.Entry<Pattern, IntUnaryOperator>> readings;

    PageLayout(List<String> lines) {
        this.lines = List.copyOf(lines);
        this.paragraph = new ArrayList<>();
        this.heights = new ArrayList<>();
        this.front = EnumSet.noneOf(Front.class);
        this.readings = List.of(
            Map.entry(COMMENT_LINE, at -> at + 1),
            Map.entry(VERBATIM, this::verbatim),
            Map.entry(COMMENT_BLOCK, at -> this.closed(at, COMMENT_BLOCK.asPredicate())),
            Map.entry(TABLE, this::table),
            Map.entry(EXAMPLE, at -> this.ended(at, EXAMPLE_PADDING / 2)),
            Map.entry(BLOCK_TITLED, at -> this.ended(at, BLOCK_TITLE)),
            Map.entry(FIELD_ENTRY, this::field),
            Map.entry(HEADING_LINE, at -> this.ended(at, HEADING)),
            Map.entry(BLANK, at -> this.ended(at, 0)),
            Map.entry(MARKUP, at -> this.ended(at, 0)),
            Map.entry(LIST_MARKER, this::item)
        );
    }

    /*
     * The pages of the laid-out blocks are spread by a twentieth, which stands for the room left at
     * the foot of a page when the next block does not fit, and a table of contents and a title page
     * are added as the whole pages they take. An example block is opened and closed by the same
     * delimiter, so each delimiter stands for half of the room its border and padding take.
     */
    double pages() {
        int at = 0;
        while (at < this.lines.size()) {
            at = this.step(at);
        }
        this.flushed();
        double laid = this.heights.stream().mapToDouble(Double::doubleValue).sum();
        return laid / PAGE * SPREAD + this.front.stream().mapToDouble(Front::pages).sum();
    }

    private int step(int at) {
        String line = this.lines.get(at);
        Arrays.stream(Front.values()).filter(part -> part.declaredBy(line)).forEach(this.front::add);
        return this.readings.stream()
            .filter(reading -> reading.getKey().matcher(line).find())
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(this::prose)
            .applyAsInt(at);
    }

    private int ended(int at, double height) {
        this.flushed();
        this.heights.add(height);
        return at + 1;
    }

    private int prose(int at) {
        this.paragraph.add(this.lines.get(at).strip());
        return at + 1;
    }

    private int item(int at) {
        this.flushed();
        return this.prose(at);
    }

    private int field(int at) {
        Matcher entry = FIELD_ENTRY.matcher(this.lines.get(at));
        int written = entry.find() ? Optional.ofNullable(entry.group(1)).map(String::length).orElse(0) : 0;
        return this.ended(at, FIELD + written / FIELD_CHARACTERS_PER_LINE * FIELD_LINE);
    }

    private int verbatim(int at) {
        this.flushed();
        String fence = this.lines.get(at);
        int after = this.closed(at, fence::equals);
        double wrapped = this.inside(at, after).stream()
            .mapToDouble(line -> Math.max(1, Math.ceil((double) line.length() / CODE_CHARACTERS_PER_LINE)))
            .sum();
        this.heights.add(CODE_PADDING + wrapped * CODE_LINE);
        return after;
    }

    private int table(int at) {
        this.flushed();
        int after = this.closed(at, TABLE.asPredicate());
        List<String> rows = this.inside(at, after);
        List<String> cells = Arrays.stream(CELL_SEPARATOR.split(String.join("\n", rows)))
            .map(String::strip)
            .filter(cell -> !cell.isEmpty())
            .toList();
        int columns = this.columns(at).orElseGet(() -> declaredInline(rows));
        this.heights.add(TABLE_PADDING + new TableRows(cells, columns).points());
        return after;
    }

    /*
     * Everything up to the closing line belongs to the block, and the line after the closing one is
     * where reading goes on. A block left open runs to the end of the sources.
     */
    private int closed(int opening, Predicate<String> closing) {
        return IntStream.range(opening + 1, this.lines.size())
            .filter(index -> closing.test(this.lines.get(index)))
            .findFirst()
            .orElse(this.lines.size()) + 1;
    }

    private List<String> inside(int opening, int after) {
        return this.lines.subList(opening + 1, Math.min(after - 1, this.lines.size()));
    }

    /*
     * The columns are read off the nearest cols attribute written just above the table, and off the
     * cells of its first row where no such attribute is written.
     */
    private Optional<Integer> columns(int opening) {
        int earliest = Math.max(0, opening - COLUMN_SEARCH + 1);
        return IntStream.iterate(opening, index -> index >= earliest, index -> index - 1)
            .mapToObj(index -> COLUMNS.matcher(this.lines.get(index)))
            .filter(Matcher::find)
            .map(found -> counted(found.group(1)))
            .findFirst();
    }

    private static int counted(String declared) {
        Matcher repeated = COLUMN_REPEAT.matcher(declared);
        if (repeated.find()) {
            return Math.max(1, Integer.parseInt(repeated.group(1)));
        }
        return Math.max(1, (int) Arrays.stream(declared.split("[,;]")).filter(spec -> !spec.isBlank()).count());
    }

    private static int declaredInline(List<String> rows) {
        return rows.stream()
            .filter(row -> !row.isBlank())
            .findFirst()
            .map(row -> (int) row.chars().filter(character -> character == '|').count())
            .map(count -> Math.max(1, count))
            .orElse(1);
    }

    private void flushed() {
        if (this.paragraph.isEmpty()) {
            return;
        }
        int written = String.join(" ", this.paragraph).length();
        boolean listed = LIST_MARKER.matcher(this.paragraph.getFirst()).find();
        this.heights.add(
            listed
                ? written / ITEM_CHARACTERS_PER_LINE * LINE + ITEM_GAP
                : written / CHARACTERS_PER_LINE * LINE + PARAGRAPH_GAP
        );
        this.paragraph.clear();
    }

    /*
     * The pages a document takes before its body: a table of contents, and a title page.
     */
    private enum Front {

        CONTENTS(CONTENTS_ATTRIBUTE, CONTENTS_PAGES),

        TITLE(TITLE_PAGE, 1);

        private final Pattern declaration;

        private final double pages;

        Front(Pattern declaration, double pages) {
            this.declaration = declaration;
            this.pages = pages;
        }

        boolean declaredBy(String line) {
            return this.declaration.matcher(line).find();
        }

        double pages() {
            return this.pages;
        }
    }

    /*
     * The rows of one table. A row is as tall as its tallest cell, and a cell wraps at its share of
     * the width of the page.
     */
    private record TableRows(List<String> cells, int columns) {

        double points() {
            int rows = Math.max(1, (this.cells().size() + this.columns() - 1) / this.columns());
            double width = Math.max(TABLE_CHARACTERS_PER_LINE / this.columns(), NARROWEST_CELL);
            return IntStream.range(0, rows)
                .mapToDouble(row -> this.tallest(row, width) * LINE + ROW_PADDING)
                .sum();
        }

        private double tallest(int row, double width) {
            int from = Math.min(row * this.columns(), this.cells().size());
            int to = Math.min(from + this.columns(), this.cells().size());
            double tallest = this.cells().subList(from, to).stream()
                .mapToDouble(cell -> Math.ceil(cell.length() / width))
                .max()
                .orElse(1);
            return Math.max(1, tallest);
        }
    }
}
