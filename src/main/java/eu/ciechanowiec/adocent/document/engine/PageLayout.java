package eu.ciechanowiec.adocent.document.engine;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/*
 * One pass over the expanded sources, setting each block on the pages the way the converter sets it.
 *
 * The heights are in points and follow the bundled PDF theme: body text set at 16.8 points to a line
 * on a text area 498.8 points wide and 757.6 high, code at 16.6 points to a line and 72 characters
 * to it, and the indents, gaps and frames each kind of block takes. They were measured on documents
 * converted with that theme, and the calibration test converts documents of every kind of block to
 * hold the estimate to what the converter prints. The pass reads the sources the way the converter
 * lays them out rather than the way the parser models them, because a listing, a table row or the
 * border of a framed block takes room on a page whether or not it holds prose.
 */
final class PageLayout {

    static final double LINE = 16.8;

    private static final double PARAGRAPH_GAP = 12;

    private static final double ITEM_GAP = 6;

    private static final double ITEM_INSET = 17.8;

    private static final int DEEPEST_ITEM = 3;

    private static final double FIELD_TERM = 19.8;

    private static final double FIELD_INSET = 15;

    private static final List<Double> HEADINGS = List.of(42.3, 34.2, 31.6);

    private static final double RECORD_LINE = 12.6;

    private static final double RECORD_CHARACTERS_PER_LINE = 95;

    private static final double CODE_LINE = 16.6;

    private static final int CODE_CHARACTERS_PER_LINE = 72;

    private static final double CODE_PADDING = 30;

    private static final double TABLE_PADDING = 18;

    private static final double BLOCK_TITLE = 24;

    private static final double ADMONITION_INSET = 77.8;

    private static final double ADMONITION_PADDING = 8;

    private static final int COLUMN_SEARCH = 4;

    private static final String FENCE = "```";

    private static final Pattern FRAME_DELIMITER = Pattern.compile("^(?:====+|\\*\\*\\*\\*+|____+|--)\\s*$");

    private static final Pattern COMMENT_LINE = Pattern.compile("^//(?!//)");

    private static final Pattern COMMENT_BLOCK = Pattern.compile("^////+\\s*$");

    private static final Pattern PASSTHROUGH = Pattern.compile("^\\+\\+\\+\\+\\s*$");

    private static final Pattern VERBATIM = Pattern.compile("^(?:----+|\\.\\.\\.\\.+|```.*)\\s*$");

    private static final Pattern TABLE = Pattern.compile("^[|,:!]===");

    private static final Pattern PAGE_BREAK = Pattern.compile("^<<<\\s*$");

    private static final Pattern IMAGE = Pattern.compile("^image::");

    private static final Pattern BLOCK_TITLED = Pattern.compile("^\\.[^.\\s]");

    private static final Pattern HEADING_LINE = Pattern.compile("^(=+)\\s+\\S");

    private static final Pattern FIELD_ENTRY = Pattern.compile("^(?!image|include)[^\\s:][^:]*::(?:\\s+(.*))?$");

    private static final Pattern SOURCE_RECORD = Pattern.compile("^\\[horizontal\\.source-fields]");

    private static final Pattern ADMONITION = Pattern.compile("^(?:NOTE|TIP|IMPORTANT|WARNING|CAUTION):\\s");

    private static final Pattern BLANK = Pattern.compile("^\\s*$");

    private static final Pattern CONTINUATION = Pattern.compile("^\\+\\s*$");

    private static final Pattern MARKUP = Pattern.compile(
        "(?U)^(?:\\[.*]|:[\\w-]+!?:.*|ifn?def::|ifeval::|endif::|include::|toc::)"
    );

    private static final Pattern LIST_MARKER = Pattern.compile("^\\s*([*\\-]+|\\.+|\\d+\\.|[a-zA-Z]\\.)\\s");

    private final List<String> lines;

    private final ToDoubleFunction<String> pictures;

    private final boolean chapters;

    private final PageFlow flow;

    private final OpenParagraph paragraph;

    private final FrameStack frames;

    private final List<Map.Entry<Pattern, IntUnaryOperator>> readings;

    /**
     * Prepares a pass over the sources of one document.
     *
     * @param lines    the expanded sources
     * @param pictures the height each block image line takes
     * @param chapters whether every section of the first level starts a page, as a chapter of a book
     */
    PageLayout(List<String> lines, ToDoubleFunction<String> pictures, boolean chapters) {
        this.lines = List.copyOf(lines);
        this.pictures = pictures;
        this.chapters = chapters;
        this.flow = new PageFlow();
        this.paragraph = new OpenParagraph(FootnoteTexts.in(lines));
        this.frames = new FrameStack();
        this.readings = List.of(
            Map.entry(COMMENT_LINE, at -> at + 1),
            Map.entry(COMMENT_BLOCK, at -> this.closed(at, COMMENT_BLOCK.asPredicate())),
            Map.entry(PASSTHROUGH, at -> this.closed(at, PASSTHROUGH.asPredicate())),
            Map.entry(VERBATIM, this::verbatim),
            Map.entry(TABLE, this::table),
            Map.entry(FRAME_DELIMITER, this::framed),
            Map.entry(PAGE_BREAK, at -> this.ended(at, this.flow::broken)),
            Map.entry(IMAGE, this::picture),
            Map.entry(BLOCK_TITLED, at -> this.ended(at, () -> this.flow.headed(BLOCK_TITLE))),
            Map.entry(HEADING_LINE, this::heading),
            Map.entry(SOURCE_RECORD, this::sourceRecord),
            Map.entry(FIELD_ENTRY, this::field),
            Map.entry(ADMONITION, this::admonition),
            Map.entry(BLANK, this::skipped),
            Map.entry(CONTINUATION, this::skipped),
            Map.entry(MARKUP, this::markup),
            Map.entry(LIST_MARKER, this::item)
        );
    }

    /*
     * The pages the body takes after the given opening height, with the part of its last page in use
     * as a fraction of a page.
     */
    double pages(double opening) {
        this.flow.flowing(opening);
        int at = this.bodyStart();
        while (at < this.lines.size()) {
            at = this.step(at);
        }
        this.paragraph.flushed(this.flow);
        return this.flow.pages();
    }

    /*
     * The header of a document, its title and the author and revision lines right below it, is set
     * as front matter rather than as part of the body.
     */
    private int bodyStart() {
        Predicate<String> unprinted = BLANK.asPredicate().or(COMMENT_LINE.asPredicate()).or(MARKUP.asPredicate());
        int title = IntStream.range(0, this.lines.size())
            .filter(index -> unprinted.negate().test(this.lines.get(index)))
            .findFirst()
            .orElse(this.lines.size());
        boolean headed = title < this.lines.size() && this.lines.get(title).startsWith("= ");
        return headed ? this.closed(title, BLANK.asPredicate()) - 1 : 0;
    }

    private int step(int at) {
        String line = this.lines.get(at);
        return this.readings.stream()
            .filter(reading -> reading.getKey().matcher(line).find())
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(this::prose)
            .applyAsInt(at);
    }

    private int ended(int at, Runnable placed) {
        this.paragraph.flushed(this.flow);
        placed.run();
        return at + 1;
    }

    private int skipped(int at) {
        this.paragraph.flushed(this.flow);
        return at + 1;
    }

    private int prose(int at) {
        if (this.paragraph.isEmpty() && this.frames.admonition()) {
            return this.admonition(at);
        }
        if (this.paragraph.isEmpty()) {
            this.paragraph.started(this.frames.inset(), PARAGRAPH_GAP, false);
        }
        this.paragraph.add(this.lines.get(at).strip());
        return at + 1;
    }

    private int item(int at) {
        this.paragraph.flushed(this.flow);
        Matcher marker = LIST_MARKER.matcher(this.lines.get(at));
        int depth = marker.find() ? Math.min(marker.group(1).length(), DEEPEST_ITEM) : 1;
        this.paragraph.started(this.frames.inset() + depth * ITEM_INSET, ITEM_GAP, false);
        this.paragraph.add(this.lines.get(at).substring(marker.end()).strip());
        return at + 1;
    }

    private int admonition(int at) {
        this.paragraph.flushed(this.flow);
        this.paragraph.started(this.frames.inset() + ADMONITION_INSET, PARAGRAPH_GAP + ADMONITION_PADDING, true);
        this.paragraph.add(ADMONITION.matcher(this.lines.get(at).strip()).replaceFirst(""));
        return at + 1;
    }

    private int markup(int at) {
        this.paragraph.flushed(this.flow);
        this.frames.styled(this.lines.get(at));
        return at + 1;
    }

    private int picture(int at) {
        return this.ended(at, () -> this.flow.kept(this.pictures.applyAsDouble(this.lines.get(at))));
    }

    private int heading(int at) {
        Matcher heading = HEADING_LINE.matcher(this.lines.get(at));
        int level = heading.find() ? heading.group(1).length() - 1 : 1;
        if (level == 1 && this.chapters) {
            this.ended(at, this.flow::broken);
        }
        double height = level == 0 ? 0 : HEADINGS.get(Math.min(level, HEADINGS.size()) - 1);
        return this.ended(at, () -> this.flow.headed(height));
    }

    private int field(int at) {
        Matcher entry = FIELD_ENTRY.matcher(this.lines.get(at));
        String written = entry.find() ? Optional.ofNullable(entry.group(1)).orElse("") : "";
        double perLine = PrintedText.perLine(PrintedPictures.WIDTH - this.frames.inset() - FIELD_INSET);
        double description = written.isBlank() ? 0 : PrintedText.lines(PrintedText.length(written), perLine) * LINE;
        return this.ended(at, () -> this.flow.flowing(FIELD_TERM + description + PARAGRAPH_GAP));
    }

    /*
     * The fields of a source record print small and close together, each value wrapping beside its term.
     */
    private int sourceRecord(int at) {
        this.paragraph.flushed(this.flow);
        int after = this.closed(at, BLANK.asPredicate());
        double rows = this.inside(at, after).stream()
            .map(FIELD_ENTRY::matcher)
            .filter(Matcher::find)
            .map(entry -> Optional.ofNullable(entry.group(1)).orElse(""))
            .mapToDouble(value -> PrintedText.lines(PrintedText.length(value), RECORD_CHARACTERS_PER_LINE))
            .sum();
        this.flow.flowing(rows * RECORD_LINE);
        return after;
    }

    private int verbatim(int at) {
        this.paragraph.flushed(this.flow);
        String fence = this.lines.get(at).strip();
        String closing = fence.startsWith(FENCE) ? FENCE : fence;
        int after = this.closed(at, line -> closing.equals(line.strip()));
        double wrapped = this.inside(at, after).stream()
            .mapToDouble(line -> PrintedText.lines(line.stripTrailing().length(), CODE_CHARACTERS_PER_LINE))
            .sum();
        this.flow.flowing(CODE_PADDING + wrapped * CODE_LINE);
        return after;
    }

    private int table(int at) {
        this.paragraph.flushed(this.flow);
        String fence = this.lines.get(at).charAt(0) + "===";
        int after = this.closed(at, line -> line.startsWith(fence));
        List<String> above = this.lines.subList(Math.max(0, at - COLUMN_SEARCH + 1), at + 1);
        this.flow.flowing(TABLE_PADDING);
        TableRows.read(above, this.inside(at, after)).flowed(this.flow, this.paragraph.footnotes());
        return after;
    }

    private int framed(int at) {
        this.paragraph.flushed(this.flow);
        this.frames.delimited(this.lines.get(at).strip(), this.flow);
        return at + 1;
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
}
