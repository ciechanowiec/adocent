package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;

/**
 * Every list inside a cell of a converted DOCX, with the air between its items taken out.
 *
 * <p>An item of a list takes the space between paragraphs that the document as a whole hands out.
 * Between paragraphs of prose that space is what separates them. Inside a cell it puts a blank line
 * between every two items and makes a cell of five items as tall as a paragraph of ten lines. A list
 * outside a table keeps the space, and the record of a source has a compaction of its own.
 */
record CompactTableCellLists() implements PartTransform {

    private static final XmlRewrite TABLES = new XmlRewrite(WordTable.tables().pattern());

    private static final XmlRewrite CELLS = new XmlRewrite(WordTable.cells().pattern());

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite(WordTable.paragraphs().pattern());

    private static final String NUMBERING = "<w:numPr>";

    @Override
    public String applied(String xml) {
        return TABLES.in(
            xml,
            table -> WordTable.records(table.group())
                ? table.group()
                : CELLS.in(
                    table.group(),
                    cell -> PARAGRAPHS.in(cell.group(), paragraph -> compacted(paragraph.group()))
                )
        );
    }

    private static String compacted(String paragraph) {
        if (!paragraph.contains(NUMBERING)) {
            return paragraph;
        }
        return EdgeSpacing.set(EdgeSpacing.set(paragraph, "before", "0"), "after", "0");
    }
}
