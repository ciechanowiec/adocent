package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * The place a cell starting in a row above continues in, written in the column it starts at.
 *
 * <p>The place spans as many columns as the cell, merges with the cell above it, and holds a
 * paragraph without properties, so a word processor finds the paragraph a cell must hold.
 *
 * @param width the number of columns the cell spans
 */
public record CellContinuation(int width) implements GridSlot {

    @Override
    public String markup(Body body, TableColumns columns) {
        return "<w:tc><w:tcPr><w:gridSpan w:val=\"%d\" /><w:vMerge w:val=\"continue\" /></w:tcPr><w:p><w:pPr /></w:p>"
            .formatted(this.width()) + "</w:tc>";
    }

    @Override
    public String text() {
        return "";
    }
}
