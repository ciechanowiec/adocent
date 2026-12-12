package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;

/**
 * Every cell of a converted DOCX, with equal air above and below what it says.
 *
 * <p>A paragraph of a cell carries no style, so it takes the space below itself that the document as
 * a whole hands out, while the cell offers no room above at all. The text then sits against the top
 * edge and floats well clear of the bottom one. Taking the space off the top of the first paragraph
 * and the bottom of the last leaves both edges to the margins of the cell, which are already equal.
 *
 * <p>A cell holding several paragraphs keeps the space between them, since only its outermost
 * paragraphs are touched. The record of a source has a compaction of its own and is left alone.
 */
record SymmetricTableCells() implements PartTransform {

    private static final XmlRewrite TABLES = new XmlRewrite(WordTable.tables().pattern());

    private static final XmlRewrite CELLS = new XmlRewrite(WordTable.cells().pattern());

    @Override
    public String applied(String xml) {
        return TABLES.in(
            xml,
            table -> WordTable.records(table.group())
                ? table.group()
                : CELLS.in(table.group(), cell -> evened(cell.group()))
        );
    }

    /*
     * The last paragraph is settled first, because settling the first can change where the last
     * begins, whereas the reverse cannot. Where a cell holds one paragraph alone, that paragraph is
     * settled on both of its sides.
     */
    private static String evened(String cell) {
        List<MatchResult> paragraphs = WordTable.paragraphs().matcher(cell).results().toList();
        if (paragraphs.isEmpty()) {
            return cell;
        }
        MatchResult last = paragraphs.getLast();
        String written = cell.substring(0, last.start()) + EdgeSpacing.set(last.group(), "after", "0")
            + cell.substring(last.end());
        Matcher first = WordTable.paragraphs().matcher(written);
        return first.find()
            ? written.substring(0, first.start()) + EdgeSpacing.set(first.group(), "before", "0")
                + written.substring(first.end())
            : written;
    }
}
