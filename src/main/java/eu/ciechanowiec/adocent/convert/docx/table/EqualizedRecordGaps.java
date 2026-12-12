package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Equal air above and below every record of where a bibliography entry came from.
 *
 * <p>The gap over such a record is whatever the label above it asks for below itself, and the gap
 * under it is whatever the label below asks for above itself, which a word processor takes as none.
 * Asking both neighbors of a record for the same space makes the record sit evenly between them. A
 * label standing between two records is a neighbor twice over and is asked once.
 */
record EqualizedRecordGaps() implements PartTransform {

    private static final Pattern TRAILING = Pattern.compile(
        "<w:p><w:pPr>((?:(?!</w:p>).)*?)</w:pPr>((?:(?!</w:p>).)*?)</w:p>(\\s*)$", Pattern.DOTALL
    );

    private static final Pattern LEADING = Pattern.compile(
        "^(\\s*)<w:p><w:pPr>((?:(?!</w:p>).)*?)(</w:pPr>)", Pattern.DOTALL
    );

    private static final String GAP = "<w:spacing w:before=\"120\" w:after=\"120\" />";

    @Override
    public String applied(String xml) {
        StringBuilder built = new StringBuilder(xml.length());
        Matcher tables = WordTable.tables().matcher(xml);
        int position = 0;
        boolean following = false;
        while (tables.find()) {
            String table = tables.group();
            built.append(between(xml.substring(position, tables.start()), following, table)).append(table);
            following = WordTable.records(table);
            position = tables.end();
        }
        return built.append(led(xml.substring(position), following)).toString();
    }

    /*
     * The stretch of the document lying before one table, asked for the gap under the record it
     * follows and for the gap over the record it runs into.
     */
    private static String between(String segment, boolean following, String table) {
        String led = led(segment, following);
        return WordTable.records(table) ? asked(led, TRAILING, 1) : led;
    }

    /*
     * A stretch of the document opening under a record, whose first paragraph is asked for the gap.
     */
    private static String led(String segment, boolean following) {
        return following ? asked(segment, LEADING, 2) : segment;
    }

    /*
     * The paragraph nearest the record in one stretch of the document, asking for the gap. The space
     * goes at the end of what the paragraph declares for itself, and a paragraph already asking for
     * it is left as it is.
     */
    private static String asked(String segment, Pattern nearest, int properties) {
        Matcher paragraph = nearest.matcher(segment);
        if (!paragraph.find() || paragraph.group(properties).contains(GAP)) {
            return segment;
        }
        int at = paragraph.end(properties);
        return segment.substring(0, at) + GAP + segment.substring(at);
    }
}
