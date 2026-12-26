package eu.ciechanowiec.adocent.rule.source.workbook;

import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import eu.ciechanowiec.adocent.rule.source.markup.ContainerParts;
import eu.ciechanowiec.adocent.rule.source.markup.MarkupCursor;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;

/**
 * An archived workbook of the open format, read for the cells of its sheets.
 *
 * <p>The body of the content part holds the sheets in the order the workbook shows them, each naming
 * itself. Rows follow one another, and so do the cells of a row, and a row or a cell written once may
 * stand for several repeated ones, so the rows and columns are counted with every repetition. A cell
 * merged over its neighbours hides them behind covered cells, which count as columns and hold
 * nothing. The text of a cell is the paragraphs the file stores as its shown text, which for a number
 * is the number as the writing program showed it. The value behind it is not read.
 *
 * <p>A comment on a cell is not the cell's text, and neither is any other text of the body that no
 * cell holds. Both are kept apart from the cells, where the search still finds them and no locator
 * reaches them. Text outside the body, such as the literal parts of number formats, is not read.
 */
final class OpenWorkbook {

    private static final String CONTENT = "content.xml";

    private static final String OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";

    private static final String TABLE = "urn:oasis:names:tc:opendocument:xmlns:table:1.0";

    private static final String BODY = "body";

    private static final String SHEET = "table";

    private static final String ROW = "table-row";

    private static final String PARAGRAPH = "p";

    private static final String ANNOTATION = "annotation";

    private static final String SPACE = " ";

    private static final String NONE = "";

    private static final Set<String> NUMERIC = Set.of("float", "percentage", "currency", "date", "time", "boolean");

    private static final String CELL = "table-cell";

    private static final String COVERED = "covered-table-cell";

    private static final Set<String> GAPS = Set.of("s", "tab", "line-break", PARAGRAPH);

    private static final Pattern COUNT = Pattern.compile("^[0-9]{1,9}$");

    private final MarkupCursor cursor;

    private final List<String> sheets;

    private final CellLayout layout;

    private OpenWorkbook(MarkupCursor cursor) {
        this.cursor = cursor;
        this.sheets = new ArrayList<>();
        this.layout = new CellLayout();
    }

    /**
     * Reads the cells of an archived workbook of the open format.
     *
     * @param file the archived workbook
     * @return the cells of its sheets, with the text of its body that no cell holds
     * @throws IOException when the container or its content part cannot be read, or when the workbook
     *                     holds more than a workbook is read into
     */
    static WorkbookCells read(Path file) throws IOException {
        try {
            return ContainerParts.within(file, archive -> ContainerParts.read(archive, CONTENT, OpenWorkbook::laid))
                .orElseThrow(() -> new IOException("The workbook holds no content part"));
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
    }

    private static WorkbookCells laid(MarkupCursor cursor) throws XMLStreamException, IOException {
        OpenWorkbook workbook = new OpenWorkbook(cursor);
        workbook.body();
        return workbook.layout.laid(workbook.sheets);
    }

    /*
     * Everything before the body is passed over, which is where the styles and their literal text
     * stand.
     */
    private void body() throws XMLStreamException, IOException {
        int event = this.cursor.next();
        while (this.before(event)) {
            event = this.cursor.next();
        }
        if (event == XMLStreamConstants.START_ELEMENT) {
            this.within();
        }
    }

    private boolean before(int event) {
        return event != XMLStreamConstants.END_DOCUMENT && !BODY.equals(this.cursor.started(event));
    }

    private void within() throws XMLStreamException, IOException {
        int event = this.cursor.next();
        while (!this.cursor.closes(event, BODY)) {
            this.bodied(event);
            event = this.cursor.next();
        }
    }

    private void bodied(int event) throws XMLStreamException, IOException {
        switch (this.cursor.started(event)) {
            case SHEET -> this.sheet();
            case MarkupCursor.TEXT -> this.keep(this.cursor.text());
            default -> {
            }
        }
    }

    private void sheet() throws XMLStreamException, IOException {
        int position = this.sheets.size();
        this.sheets.add(this.cursor.attribute(TABLE, "name").orElse(NONE));
        int row = 1;
        int event = this.cursor.next();
        while (!this.cursor.closes(event, SHEET)) {
            row = this.rowed(event, position, row);
            event = this.cursor.next();
        }
    }

    private int rowed(int event, int position, int row) throws XMLStreamException, IOException {
        return switch (this.cursor.started(event)) {
            case ROW -> this.row(position, row);
            case MarkupCursor.TEXT -> this.kept(row);
            default -> row;
        };
    }

    /*
     * A row repeated over several rows stands for all of them, so its cells cover all of them and the
     * next row starts after the last. A row past the last row of the grid stands just past it, so no
     * count of repetitions carries the numbering round.
     */
    private int row(int position, int first) throws XMLStreamException, IOException {
        int repeat = this.repeated("number-rows-repeated", SheetAddress.LAST_ROW);
        GridStretch rows = new GridStretch(first, first + repeat - 1);
        int column = 1;
        int event = this.cursor.next();
        while (!this.cursor.closes(event, ROW)) {
            column = this.celled(event, position, rows, column);
            event = this.cursor.next();
        }
        return Math.min(first + repeat, SheetAddress.LAST_ROW + 1);
    }

    private int celled(
        int event, int position, GridStretch rows, int column
    ) throws XMLStreamException, IOException {
        return switch (this.cursor.started(event)) {
            case CELL, COVERED -> this.cell(position, rows, column);
            case MarkupCursor.TEXT -> this.kept(column);
            default -> column;
        };
    }

    /*
     * A cell repeated over several columns stands for all of them, and the next cell starts after the
     * last, or just past the last column of the grid.
     */
    private int cell(int position, GridStretch rows, int column) throws XMLStreamException, IOException {
        String name = this.cursor.read().getLocalName();
        int repeat = this.repeated("number-columns-repeated", SheetAddress.LAST_COLUMN);
        boolean numeric = this.cursor.attribute(OFFICE, "value-type").filter(NUMERIC::contains).isPresent();
        List<String> paragraphs = new ArrayList<>();
        int event = this.cursor.next();
        while (!this.cursor.closes(event, name)) {
            paragraphs.add(this.held(event));
            event = this.cursor.next();
        }
        GridStretch columns = new GridStretch(column, column + repeat - 1);
        SheetCell cell = new SheetCell(position, rows, columns, String.join(SPACE, paragraphs), numeric);
        this.layout.add(cell);
        return Math.min(column + repeat, SheetAddress.LAST_COLUMN + 1);
    }

    /*
     * What an element inside a cell adds to the text of the cell: a paragraph adds its text, a
     * comment adds nothing to the cell and is kept apart, and a table nested in the cell adds all of
     * its text.
     */
    private String held(int event) throws XMLStreamException, IOException {
        return switch (this.cursor.started(event)) {
            case PARAGRAPH -> this.paragraph();
            case ANNOTATION -> {
                this.annotate();
                yield NONE;
            }
            case SHEET -> this.cursor.gathered();
            default -> NONE;
        };
    }

    /*
     * A paragraph may hold another, inside a frame or a text box standing in its line, so the
     * paragraph ends where the paragraphs opened inside it have ended too, and a paragraph inside
     * it stands apart from the text around it.
     */
    private String paragraph() throws XMLStreamException, IOException {
        StringBuilder text = new StringBuilder();
        int depth = 0;
        int event = this.cursor.next();
        while (depth > 0 || !this.cursor.closes(event, PARAGRAPH)) {
            int nesting = this.nesting(event);
            depth += nesting;
            CellBudget.extended(text, nesting < 0 ? SPACE : this.spoken(event));
            event = this.cursor.next();
        }
        return text.toString();
    }

    private int nesting(int event) {
        boolean opened = PARAGRAPH.equals(this.cursor.started(event));
        boolean closed = this.cursor.closes(event, PARAGRAPH);
        return Boolean.compare(opened, closed);
    }

    /*
     * Text inside a paragraph joins the text before it, since a span ends wherever the formatting
     * changes, which can be in the middle of a word. A space, a tab and a line break read as a space.
     */
    private String spoken(int event) throws XMLStreamException, IOException {
        String name = this.cursor.started(event);
        if (ANNOTATION.equals(name)) {
            this.annotate();
            return NONE;
        }
        return MarkupCursor.TEXT.equals(name) ? this.cursor.text() : this.gap(name);
    }

    private String gap(String name) {
        return GAPS.contains(name) ? SPACE : NONE;
    }

    /*
     * A comment is read whole, each element of it apart from the next, and kept outside every cell.
     */
    private void annotate() throws XMLStreamException, IOException {
        this.keep(this.cursor.gathered());
    }

    /*
     * Text standing between rows or cells rather than in a cell belongs to no cell, and the reading
     * stays where it stood.
     */
    private int kept(int standing) throws IOException {
        this.keep(this.cursor.text());
        return standing;
    }

    private void keep(String text) throws IOException {
        this.layout.aside(text);
    }

    private int repeated(String name, int limit) {
        return this.cursor.attribute(TABLE, name)
            .filter(count -> COUNT.matcher(count).matches())
            .map(Integer::parseInt)
            .filter(count -> count > 0)
            .map(count -> Math.min(count, limit))
            .orElse(1);
    }
}
