package eu.ciechanowiec.adocent.convert;

import java.util.regex.Pattern;

/**
 * Every cell of prose in a converted DOCX, filling its column the way the prose around it does.
 *
 * <p>Body prose is justified, and the converter nevertheless writes an explicit left alignment onto
 * every paragraph of every cell, taken from the alignment of the column. A cell of prose then reads
 * ragged beside the justified prose around it, so the default alignment is promoted to justified.
 *
 * <p>Four cells keep the alignment they have. A cell an author aligned deliberately is not a default.
 * Code is left aligned for the reason code is always left aligned. The record of a source holds paths
 * and digests that should not be stretched across a column. A cell whose text is bold is the header
 * of its column, which arrives carrying no mark of its own beyond that, and a header that wraps would
 * have its words spread across the column.
 */
record JustifiedTableCells() implements PartTransform {

    private static final XmlRewrite TABLES = new XmlRewrite(WordTable.tables().pattern());

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite("<w:p\\b.*?</w:p>");

    private static final XmlRewrite LEFT = new XmlRewrite("<w:jc w:val=\"left\"\\s*/>");

    private static final Pattern BOLD = Pattern.compile("<w:b\\s*/>");

    private static final String CODE = "w:val=\"SourceCode\"";

    @Override
    public String applied(String xml) {
        return TABLES.in(
            xml,
            table -> WordTable.records(table.group())
                ? table.group()
                : PARAGRAPHS.in(table.group(), paragraph -> justified(paragraph.group()))
        );
    }

    private static String justified(String paragraph) {
        if (paragraph.contains(CODE) || BOLD.matcher(paragraph).find()) {
            return paragraph;
        }
        return LEFT.in(paragraph, _ -> "<w:jc w:val=\"both\" />");
    }
}
