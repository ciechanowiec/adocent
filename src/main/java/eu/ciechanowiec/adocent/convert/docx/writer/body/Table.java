package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ItemNumbering;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.MarkerLevel;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.util.Optional;

/**
 * A table, with its caption when it has one.
 *
 * <p>A table opens a passage before anything of it is written, so the first paragraph of body text
 * in it, or after it when it holds none, is a first paragraph. The caption is a plain paragraph in
 * the table caption style, written before the table and set compact like any plain paragraph inside
 * a table or a list, and the table carries its text as its description too. The table names its
 * style, its width and how it is laid out, and its cells are written as paragraphs inside a table.
 * A table with an identifier is written inside the bookmark of that identifier, around its caption
 * as well. A table standing in a list item is indented as far as the text of the item, carries the
 * marker of the item in the place of a paragraph, and takes its caption and its cells out of the
 * item, so that none of them is numbered.
 *
 * @param identity the identifier of the table, or nothing when it carries none
 * @param caption  the caption of the table, empty when it has none
 * @param style    the table style the table is set in
 * @param grid     the columns and rows of the table
 */
public record Table(Optional<String> identity, Inlines caption, String style, TableGrid grid) implements Block {

    /**
     * The empty paragraph standing between two tables that meet, and closing a cell that ends with a
     * table, where a word processor expects a paragraph.
     */
    static final String SEPARATOR = "<w:p />";

    /**
     * The style of the caption of a table.
     */
    static final String CAPTION = "TableCaption";

    @Override
    public void written(Body body) {
        Bookmark.around(this.identity(), body, this::framed);
    }

    @Override
    public String text() {
        return this.caption().text() + this.grid().text();
    }

    private void framed(Body around) {
        Optional<ItemNumbering> item = around.look().item();
        item.ifPresent(ItemNumbering::passed);
        Body body = around.unnumbered();
        body.writing().passageOpened();
        if (!this.caption().isEmpty()) {
            new Paragraph(this.caption(), true).written(body.styled(CAPTION));
        }
        body.writing().tableOpened();
        String rows = this.grid().rows(body);
        body.writing().tableClosed();
        body.element("<w:tbl>" + this.properties(item) + this.grid().columns().grid() + rows + "</w:tbl>");
    }

    private String properties(Optional<ItemNumbering> item) {
        String described = this.caption().text();
        String indentation = item.map(
            numbering -> "<w:jc w:val=\"left\" /><w:tblInd w:w=\"%d\" w:type=\"dxa\" />"
                .formatted(MarkerLevel.indent(numbering.level()))
        ).orElse("");
        return "<w:tblPr><w:tblStyle w:val=\"%s\" />".formatted(XmlText.escaped(this.style()))
            + this.grid().columns().width(indentation) + this.grid().look()
            + (described.isEmpty() ? "" : "<w:tblCaption w:val=\"%s\" />".formatted(XmlText.escaped(described)))
            + "</w:tblPr>";
    }
}
