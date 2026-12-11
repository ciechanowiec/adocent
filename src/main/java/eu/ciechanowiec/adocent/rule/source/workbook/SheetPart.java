package eu.ciechanowiec.adocent.rule.source.workbook;

import eu.ciechanowiec.adocent.rule.source.markup.MarkupCursor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;

/**
 * One worksheet part of a workbook of the office format, read for its cells.
 *
 * <p>A row states its number and a cell states its reference, and both may leave it out, in which
 * case the row follows the row before it and the cell follows the cell before it in its row. A row
 * past the last row of the grid stands just past it, as a column past the last column does. The
 * type a cell states decides what its stored value is: an entry of the table of shared strings, a
 * string held inline, or the literal the file stores, which is the text of the cell in every other
 * case. A cell stating no type holds a number.
 *
 * @param position the position of the worksheet among the worksheets of the workbook
 * @param strings  the table of shared strings of the workbook
 * @param layout   the text of the workbook laid out so far, which every cell read is added to
 */
record SheetPart(int position, List<String> strings, CellLayout layout) {

    private static final String ROW = "row";

    private static final String CELL = "c";

    private static final String VALUE = "v";

    private static final String INLINE = "is";

    private static final String REFERENCE = "r";

    private static final String SHARED = "s";

    private static final String NUMBER = "n";

    private static final String INLINE_TYPE = "inlineStr";

    private static final Set<String> NUMERIC = Set.of(NUMBER, "b", "d");

    private static final Pattern CELL_REFERENCE = Pattern.compile("^([A-Z]+)[0-9]+$");

    private static final Pattern DIGITS = Pattern.compile("^[0-9]{1,9}$");

    SheetPart {
        strings = List.copyOf(strings);
    }

    /**
     * Reads the cells of the worksheet into the layout of the workbook.
     *
     * @param cursor the reader of the worksheet part, standing before its first event
     * @return the layout the cells were added to
     * @throws IOException        when the cells ask for more than the budget of the workbook allows
     * @throws XMLStreamException when the part is not well-formed
     */
    CellLayout read(MarkupCursor cursor) throws XMLStreamException, IOException {
        Place place = new Place(0, 0);
        int event = cursor.next();
        while (event != XMLStreamConstants.END_DOCUMENT) {
            String name = cursor.started(event);
            place = place.after(cursor, name);
            if (CELL.equals(name)) {
                this.layout().add(this.cell(cursor, place));
            }
            event = cursor.next();
        }
        return this.layout();
    }

    /*
     * The type is read where the cell opens, before its content is, and the content is read to the
     * end of the cell.
     */
    private SheetCell cell(MarkupCursor cursor, Place place) throws IOException, XMLStreamException {
        String type = cursor.attribute("t").orElse(NUMBER);
        List<Piece> pieces = new ArrayList<>();
        int event = cursor.next();
        while (!cursor.closes(event, CELL)) {
            pieces.add(piece(cursor, event));
            event = cursor.next();
        }
        return new SheetCell(
            this.position(),
            GridStretch.of(place.row()),
            GridStretch.of(place.column()),
            this.text(type, pieces),
            NUMERIC.contains(type)
        );
    }

    private String text(String type, List<Piece> pieces) {
        String value = joined(pieces, false);
        if (SHARED.equals(type)) {
            return this.shared(value);
        }
        return INLINE_TYPE.equals(type) ? joined(pieces, true) : value;
    }

    private String shared(String value) {
        return Optional.of(value)
            .filter(index -> DIGITS.matcher(index).matches())
            .map(Integer::parseInt)
            .filter(index -> index < this.strings().size())
            .map(this.strings()::get)
            .orElse("");
    }

    private static Piece piece(MarkupCursor cursor, int event) throws IOException, XMLStreamException {
        return switch (cursor.started(event)) {
            case VALUE -> new Piece(false, cursor.elementText());
            case INLINE -> new Piece(true, cursor.runs(INLINE));
            default -> new Piece(false, "");
        };
    }

    private static String joined(List<Piece> pieces, boolean inline) {
        return pieces.stream().filter(piece -> piece.inline() == inline).map(Piece::text).collect(Collectors.joining());
    }

    /*
     * What one element inside a cell holds: its stored value, or the runs of a string held inline.
     */
    private record Piece(boolean inline, String text) {
    }

    /*
     * The row and the column the reading stands at, moved by every row and cell that opens.
     */
    private record Place(int row, int column) {

        Place after(MarkupCursor cursor, String name) {
            return switch (name) {
                case ROW -> new Place(
                    Math.min(number(cursor.attribute(REFERENCE)).orElse(this.row() + 1), SheetAddress.LAST_ROW + 1), 0
                );
                case CELL -> new Place(
                    this.row(), cursor.attribute(REFERENCE).flatMap(Place::column).orElse(this.column() + 1)
                );
                default -> this;
            };
        }

        private static Optional<Integer> number(Optional<String> written) {
            return written.filter(digits -> DIGITS.matcher(digits).matches()).map(Integer::parseInt);
        }

        private static Optional<Integer> column(String reference) {
            Matcher matched = CELL_REFERENCE.matcher(reference);
            return Optional.of(matched).filter(Matcher::matches).map(match -> SheetAddress.column(match.group(1)));
        }
    }
}
