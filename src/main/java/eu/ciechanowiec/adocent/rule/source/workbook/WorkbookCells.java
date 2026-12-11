package eu.ciechanowiec.adocent.rule.source.workbook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorPlace;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The text of an archived workbook in the form a quote is searched for in, with every cell kept where
 * its text falls in that text.
 *
 * <p>The text is the cells of every worksheet in the order of the grid: sheet after sheet in the
 * order the workbook lists them, row after row, and cell after cell within a row, each separated from
 * the next by one space. A cell is a cell only when it has text. The text of each cell is collapsed as
 * the whole-file search collapses text, so the search and a locator naming cells read the same text,
 * and the cells a locator names are one stretch of it. Text of the file that belongs to no cell, such
 * as a comment, follows the last sheet, where the search still finds it and no locator reaches it.
 */
public final class WorkbookCells {

    private static final int SHOWN = 3;

    private final String text;

    private final List<String> sheets;

    private final CellTable table;

    /**
     * Keeps the text of a workbook with the places of its cells.
     *
     * @param text   the collapsed text
     * @param sheets the names of the worksheets, in the order the workbook lists them
     * @param table  where each cell that has text stands, in the order of the grid
     */
    WorkbookCells(String text, List<String> sheets, CellTable table) {
        this.text = text;
        this.sheets = List.copyOf(sheets);
        this.table = table;
    }

    /**
     * Reads the cells of an archived workbook, the way the suffix of its name says to read them.
     *
     * @param file the archived workbook
     * @return the cells
     * @throws IOException when the workbook or one of its parts cannot be read, or when it holds more
     *                     than a workbook is read into
     */
    public static WorkbookCells read(Path file) throws IOException {
        return ArchiveKind.of(file) == ArchiveKind.OPEN_SHEET ? OpenWorkbook.read(file) : OfficeWorkbook.read(file);
    }

    /**
     * Says whether a file is read by its cells.
     *
     * @param file the archived file
     * @return whether it is a workbook of either format
     */
    public static boolean gridded(Path file) {
        ArchiveKind kind = ArchiveKind.of(file);
        return kind == ArchiveKind.SHEET || kind == ArchiveKind.OPEN_SHEET;
    }

    /**
     * Gives the searched text.
     *
     * @return the collapsed text
     */
    public String text() {
        return this.text;
    }

    /**
     * Gives the names of the worksheets.
     *
     * @return the names, in the order the workbook lists them
     */
    public List<String> sheets() {
        return this.sheets;
    }

    /**
     * Gives where every cell that has text stands.
     *
     * @return the places of the cells, in the order of the grid
     */
    @SuppressFBWarnings(
        justification = "Only the workbook package adds cells, so a reader in another package can only read the table",
        value = "EI_EXPOSE_REP"
    )
    public CellTable table() {
        return this.table;
    }

    /**
     * Gives the worksheets a locator's sheet name resolves to.
     *
     * <p>A name written exactly as a worksheet is named resolves to that worksheet. Otherwise the
     * name resolves to every worksheet named the same way in another letter case, since both formats
     * resolve their own sheet references without regard to case, and that is one worksheet or several.
     *
     * @param name the sheet name as the locator writes it
     * @return the positions of the worksheets, none when no worksheet goes by the name
     */
    public List<Integer> matching(String name) {
        List<Integer> exact = this.positions(name::equals);
        return exact.isEmpty() ? this.positions(name::equalsIgnoreCase) : exact.subList(0, 1);
    }

    /**
     * Says whether the cells an address names on a sheet carry a quote whole, without cutting a number.
     *
     * @param sheet   the position of the worksheet the address resolved to
     * @param address the address
     * @param quote   the quote, collapsed as the text is
     * @return whether an occurrence lies wholly within the named cells
     */
    public boolean carries(int sheet, SheetAddress address, String quote) {
        int[] named = IntStream.range(0, this.table.size())
            .filter(index -> this.table.within(index, sheet, address))
            .toArray();
        return named.length > 0
            && this.found(quote, this.table.start(named[0]), this.table.end(named[named.length - 1]))
                .findAny()
                .isPresent();
    }

    /**
     * Names the places the first occurrences of a quote stand in, as many as a message can name.
     *
     * @param quote the quote, collapsed as the text is
     * @param cells whether to name a place inside one cell by that cell rather than by its row
     * @return each place, once, in the order the occurrences are found
     */
    public List<LocatorPlace> places(String quote, boolean cells) {
        return this.found(quote, 0, this.text.length())
            .map(start -> this.place(start, start + quote.length(), cells))
            .flatMap(Optional::stream)
            .distinct()
            .limit(SHOWN)
            .toList();
    }

    /*
     * The offsets of the occurrences of a quote lying wholly between two offsets, leaving out every
     * one that begins or ends inside the text of a number.
     */
    private Stream<Integer> found(String quote, int from, int to) {
        if (quote.isEmpty()) {
            return Stream.empty();
        }
        return Stream.iterate(
            this.text.indexOf(quote, from),
            start -> start >= 0 && start + quote.length() <= to,
            start -> this.text.indexOf(quote, start + 1)
        ).filter(start -> this.whole(start, start + quote.length()));
    }

    private boolean whole(int start, int end) {
        return this.cell(start).stream().noneMatch(index -> this.table.cuts(index, start))
            && this.cell(end - 1).stream().noneMatch(index -> this.table.cuts(index, end));
    }

    /*
     * An occurrence is a place a locator can name only when it lies in cells of one sheet.
     */
    private Optional<LocatorPlace> place(int start, int end, boolean cells) {
        return this.cell(start)
            .stream()
            .boxed()
            .findFirst()
            .flatMap(
                first -> this.cell(end - 1)
                    .stream()
                    .filter(last -> this.table.sheet(last) == this.table.sheet(first))
                    .mapToObj(last -> this.described(first, last, cells))
                    .findFirst()
            );
    }

    private LocatorPlace described(int first, int last, boolean cells) {
        Optional<String> sheet = Optional.of(this.sheets.get(this.table.sheet(first)));
        if (cells && first == last) {
            return new LocatorPlace(
                sheet, LocatorWord.CELL, "%s%d".formatted(
                    SheetAddress.letters(this.table.columns(first).first()), this.table.rows(first).first()
                )
            );
        }
        int from = this.table.rows(first).first();
        int to = this.table.rows(last).last();
        return from == to ? new LocatorPlace(sheet, LocatorWord.ROW, Integer.toString(from))
            : new LocatorPlace(sheet, LocatorWord.ROWS, "%d-%d".formatted(from, to));
    }

    /*
     * The cell whose text holds a character of the text: the last cell starting at or before it,
     * when the character lies before that cell's end.
     */
    private OptionalInt cell(int offset) {
        int low = 0;
        int high = this.table.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (this.table.start(middle) <= offset) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return IntStream.of(low)
            .filter(found -> found < this.table.size())
            .filter(found -> this.table.holds(found, offset))
            .findFirst();
    }

    private List<Integer> positions(Predicate<String> named) {
        return IntStream.range(0, this.sheets.size())
            .filter(position -> named.test(this.sheets.get(position)))
            .boxed()
            .toList();
    }
}
