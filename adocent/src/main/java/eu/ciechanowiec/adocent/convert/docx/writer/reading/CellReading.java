package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Cell;
import eu.ciechanowiec.adocent.convert.docx.writer.body.TableColumns;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.w3c.dom.Element;

/**
 * The reading of the cells of one group of columns.
 *
 * <p>The running text of a cell is a plain paragraph, so a cell holding text without a paragraph
 * around it is set compact. A cell spans the rows below it that its count of more rows says, and the
 * columns from the one it starts at to the one it ends at, both named by their specifications. A
 * count that is no whole number, or a start or an end that names no column, spans nothing more.
 *
 * @param reading        the reading of the document, which reads what the cells hold
 * @param specifications the column specifications of the group, which name the columns
 */
record CellReading(Reading reading, List<Element> specifications) {

    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,9}");

    /**
     * Copies the specifications so that the reading holds what it was given and nothing reaches them
     * after.
     */
    CellReading {
        specifications = List.copyOf(specifications);
    }

    /**
     * Reads one cell.
     *
     * @param entry the entry of the cell
     * @return the cell
     */
    Cell cell(Element entry) {
        return new Cell(
            TableColumns.alignment(entry), height(entry), this.width(entry), this.reading().paragraphs(entry, true)
        );
    }

    private static int height(Element entry) {
        return Nodes.attribute(entry, "morerows").filter(WHOLE.asMatchPredicate()).map(Integer::parseInt)
            .map(more -> more + 1).orElse(1);
    }

    private int width(Element entry) {
        Optional<Integer> start = this.column(entry, "namest");
        Optional<Integer> end = this.column(entry, "nameend");
        return start.flatMap(first -> end.map(last -> last - first + 1)).orElse(1);
    }

    private Optional<Integer> column(Element entry, String attribute) {
        List<String> names = this.specifications().stream()
            .flatMap(specification -> Nodes.attribute(specification, "colname").stream()).toList();
        return Nodes.attribute(entry, attribute).map(names::indexOf).filter(index -> index >= 0);
    }
}
