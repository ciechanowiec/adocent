package eu.ciechanowiec.adocent.convert.docx.wordml;

import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * The tables of a converted DOCX, and the pieces one of them is made of.
 *
 * <p>One kind of table stands apart from every other, which is the record of where a bibliography
 * entry came from. A source writes such a record as a description list carrying a role, the converter
 * renders it as a two-column table naming that role as its style, and the corrections that shape an
 * ordinary table would undo the receding look the record is given elsewhere.
 */
@UtilityClass
public final class WordTable {

    private static final Pattern TABLES = Pattern.compile("<w:tbl>.*?</w:tbl>", Pattern.DOTALL);

    private static final Pattern CELLS = Pattern.compile("<w:tc>.*?</w:tc>", Pattern.DOTALL);

    private static final Pattern PARAGRAPHS = Pattern.compile(
        XmlRewrite.PARAGRAPH, Pattern.DOTALL
    );

    private static final String RECORD = "<w:tblStyle w:val=\"horizontal\" />";

    /**
     * Names the shape of one table.
     *
     * @return the shape of a table
     */
    public static Pattern tables() {
        return TABLES;
    }

    /**
     * Names the shape of one cell.
     *
     * @return the shape of a cell
     */
    public static Pattern cells() {
        return CELLS;
    }

    /**
     * Names the shape of one paragraph of a cell, which may say nothing and close on itself.
     *
     * @return the shape of a paragraph
     */
    public static Pattern paragraphs() {
        return PARAGRAPHS;
    }

    /**
     * Names the style the record of a source carries.
     *
     * @return the style tag such a table declares
     */
    public static String recordStyle() {
        return RECORD;
    }

    /**
     * Tells whether one table is the record of where a bibliography entry came from.
     *
     * @param table the table to read
     * @return whether it declares the style such a record carries
     */
    public static boolean records(String table) {
        return table.contains(RECORD);
    }
}
