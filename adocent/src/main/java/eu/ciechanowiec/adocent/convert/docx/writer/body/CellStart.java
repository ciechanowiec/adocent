package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A cell placed on the grid of a table, in the row it starts in.
 *
 * <p>The cell names the columns it spans when it spans more than one, and starts a merge with the
 * rows below it when it spans more than one row. Its blocks are written with the alignment the cell
 * sets, or with the one of the column it starts in, before any alignment around the table. A cell
 * holding nothing holds a compact paragraph, which leaves alone whether the next paragraph opens a
 * passage. A cell whose last block is a table closes with an empty paragraph after it, because a
 * word processor expects a cell to end with a paragraph.
 *
 * @param cell   the cell
 * @param column the index of the column the cell starts in, from zero
 * @param width  the number of columns the cell spans
 * @param height the number of rows the cell spans
 */
public record CellStart(Cell cell, int column, int width, int height) implements GridSlot {

    private static final String EMPTY = "<w:p>" + ParagraphStyle.properties(ParagraphStyle.COMPACT) + "</w:p>";

    @Override
    public String markup(Body body, TableColumns columns) {
        List<String> properties = new ArrayList<>();
        if (this.width() > 1) {
            properties.add("<w:gridSpan w:val=\"%d\" />".formatted(this.width()));
        }
        if (this.height() > 1) {
            properties.add("<w:vMerge w:val=\"restart\" />");
        }
        String written = properties.isEmpty() ? "<w:tcPr />" : "<w:tcPr>" + String.join("", properties) + "</w:tcPr>";
        return "<w:tc>" + written + this.content(body, columns) + "</w:tc>";
    }

    @Override
    public String text() {
        return this.cell().blocks().stream().map(Block::text).collect(Collectors.joining());
    }

    private String content(Body body, TableColumns columns) {
        List<Block> blocks = this.cell().blocks();
        if (blocks.isEmpty()) {
            return EMPTY;
        }
        WrittenMarkup elements = new WrittenMarkup();
        Body cellBody = body.into(elements);
        Optional<String> alignment = this.cell().alignment().or(() -> columns.columnAlignment(this.column()));
        alignment.map(value -> cellBody.adjusted(justified(value))).orElse(cellBody).written(blocks);
        if (blocks.getLast() instanceof Table) {
            elements.add(Table.SEPARATOR);
        }
        return elements.joined();
    }

    /*
     * Writes the element by which a paragraph names its alignment.
     */
    private static String justified(String alignment) {
        return "<w:jc w:val=\"%s\" />".formatted(alignment);
    }
}
