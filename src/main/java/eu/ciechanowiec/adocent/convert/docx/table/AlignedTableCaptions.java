package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.numbering.DirectListLayout;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Table captions aligned with their table's left edge and kept with its opening row.
 *
 * <p>The source title has already been given the caption style. Its position comes from the table,
 * before fitting adds the cell margin that Word subtracts from the visible edge. Reading that
 * position also handles tables attached to nested list items without guessing their nesting level.
 */
public record AlignedTableCaptions() implements PartTransform {

    private static final XmlRewrite ABOVE = new XmlRewrite(
        "(?U)(<w:p\\b[^>]*>(?:(?!</w:p>).)*?</w:p>)(\\s*<w:tbl><w:tblPr>.*?</w:tblPr>)"
    );

    private static final Pattern STYLE = Pattern.compile("<w:pStyle w:val=\"(?:Caption|TableCaption)\"\\s*/>");

    private static final Pattern INDENT = Pattern.compile("<w:tblInd w:w=\"(\\d+)\" w:type=\"dxa\"\\s*/>");

    private static final String CAPTION = "<w:pStyle w:val=\"TableCaption\" />";

    @Override
    public String applied(String xml) {
        return ABOVE.in(xml, AlignedTableCaptions::aligned);
    }

    private static String aligned(MatchResult match) {
        String paragraph = match.group(1);
        Matcher style = STYLE.matcher(paragraph);
        if (!style.find()) {
            return match.group();
        }
        Matcher indent = INDENT.matcher(match.group(2));
        int left = indent.find() ? Integer.parseInt(indent.group(1)) : 0;
        String caption = XmlRewrite.once(paragraph, style.group(), CAPTION);
        return DirectListLayout.continued(caption, left) + match.group(2);
    }
}
