package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Every record of where a bibliography entry came from, made to recede the way it recedes elsewhere.
 *
 * <p>A source writes such a record as a description list carrying a role, and the converter renders
 * it as a two-column table whose style is named after that role. No word processor knows that style,
 * so each falls back on whatever it calls usual, which is a bordered grid at reading size. The record
 * is machine-facing and must stand behind the prose rather than in front of it, so the look it has in
 * every other rendering is written onto the table directly, which always outranks a style.
 *
 * <p>The look is four things together: no borders, rows tight enough to read as a block, small muted
 * type, and a bold term opening each row. A record already carrying the muted type is left alone, so
 * that a second run over one document does not shrink it twice.
 */
record SourceFieldsRecords() implements PartTransform {

    private static final XmlRewrite TABLES = new XmlRewrite(WordTable.tables().pattern());

    private static final XmlRewrite STYLED = new XmlRewrite(
        "(<w:pPr><w:pStyle w:val=\"[^\"]+\" />)(</w:pPr>)?"
    );

    private static final XmlRewrite ROWS = new XmlRewrite("<w:tr>.*?</w:tr>");

    private static final String MUTED
        = "<w:color w:val=\"595959\" /><w:sz w:val=\"15\" /><w:szCs w:val=\"15\" />";

    private static final String BORDERS = "<w:tblBorders>"
        + "<w:top w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\" />"
        + "<w:left w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\" />"
        + "<w:bottom w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\" />"
        + "<w:right w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\" />"
        + "<w:insideH w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\" />"
        + "<w:insideV w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\" />"
        + "</w:tblBorders>";

    private static final String MARGINS = "<w:tblCellMar>"
        + "<w:top w:w=\"0\" w:type=\"dxa\" /><w:left w:w=\"0\" w:type=\"dxa\" />"
        + "<w:bottom w:w=\"15\" w:type=\"dxa\" /><w:right w:w=\"115\" w:type=\"dxa\" />"
        + "</w:tblCellMar>";

    private static final String TIGHT
        = "<w:spacing w:before=\"0\" w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\" />";

    private static final String LAYOUT = "<w:tblLayout w:type=\"fixed\" />";

    private static final String CLOSING = "</w:rPr>";

    @Override
    public String applied(String xml) {
        return TABLES.in(xml, table -> receded(table.group()));
    }

    private static String receded(String table) {
        if (!WordTable.records(table) || table.contains(MUTED)) {
            return table;
        }
        /*
         * Both slot into the properties of the table at the place the schema gives them, which is
         * after the offset for the borders and after the layout for the margins.
         */
        String bounded = XmlRewrite.once(table, LAYOUT, BORDERS + LAYOUT + MARGINS);
        String tightened = STYLED.in(
            bounded,
            styled -> styled.group(1) + TIGHT + Optional.ofNullable(styled.group(2)).orElse("")
        );
        return ROWS.in(shrunk(tightened), row -> emboldened(row.group()));
    }

    /*
     * The muted type, added to whatever properties a run already declares and wrapped around a run
     * that declares none.
     */
    private static String shrunk(String table) {
        return table.replace(CLOSING, MUTED + CLOSING)
            .replaceAll("<w:r>(?=<w:t)", Matcher.quoteReplacement("<w:r><w:rPr>" + MUTED + CLOSING));
    }

    /*
     * The term of a row, which is everything its first cell says.
     */
    private static String emboldened(String row) {
        Matcher first = WordTable.cells().matcher(row);
        if (!first.find()) {
            return row;
        }
        return row.substring(0, first.start()) + first.group().replace("<w:rPr>", "<w:rPr><w:b />")
            + row.substring(first.end());
    }
}
