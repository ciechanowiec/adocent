package eu.ciechanowiec.adocent.convert.docx.code;

import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.Iterator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every block of code in a converted DOCX, enclosed in a box of its own.
 *
 * <p>A block of code is drawn on the page as a pale panel with a heavier edge down the side it is
 * read from, and the code stands clear of that edge. A paragraph cannot be drawn that way. A word
 * processor lays a paragraph's border out from the text towards the margin and fills the text alone,
 * so air asked for between the two is drawn as a stripe of bare paper and the panel reads as two
 * objects rather than one. Asking for none leaves the code against the edge.
 *
 * <p>A cell is filled to its margins, so a block written into a cell of its own is drawn as the page
 * draws it: the edge stands where the prose above the block starts, the fill reaches the edge, and
 * the margin of the cell is the air between the edge and the code. It is the enclosure an example is
 * already given, for the same reason.
 *
 * <p>The box is written before a wide block is fitted to the page, so that fitting measures the cell
 * the block now stands in rather than the column it stood in before. A block whose containing cell
 * states no width of its own is left as a paragraph, there being no width to build a box from.
 *
 * @param levels the corrected numbering indentation
 */
public record BoxedSourceCode(NumberingLevels levels) implements PartTransform {

    /*
     * The air between the edge of the box and the code, in twentieths of a point.
     */
    private static final int PADDING = 120;

    private static final Pattern SOURCE = Pattern.compile("(?U)<w:pStyle\\b[^>]*w:val=\"SourceCode\"");

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite(WordTable.paragraphs().pattern());

    private static final Pattern INDENT = Pattern.compile("(?U)<w:ind\\b[^>]*/>");

    private static final String EDGE = "1B3A6B";

    private static final String RULE = "E2E6EC";

    private static final String FILL = "F6F8FA";

    /*
     * A box has no header row or column, so the reference table's header formatting reaches neither.
     */
    private static final String PLAIN_LOOK = "<w:tblLook w:val=\"0600\" w:firstRow=\"0\" w:lastRow=\"0\""
        + " w:firstColumn=\"0\" w:lastColumn=\"0\" w:noHBand=\"1\" w:noVBand=\"1\" />";

    @Override
    public String applied(String xml) {
        if (!SOURCE.matcher(xml).find()) {
            return xml;
        }
        Iterator<CodeBlockArea> areas = CodeBlockArea.in(xml).iterator();
        return PARAGRAPHS.in(xml, paragraph -> this.boxed(paragraph.group(), areas.next()));
    }

    private String boxed(String paragraph, CodeBlockArea area) {
        boolean source = ParagraphProperties.in(paragraph)
            .filter(properties -> SOURCE.matcher(properties).find())
            .isPresent();
        if (!source) {
            return paragraph;
        }
        int indent = this.levels().indentOf(paragraph);
        int available = area.width() - indent;
        return available <= 2 * PADDING ? paragraph : this.written(paragraph, available, indent, area.inCell());
    }

    /*
     * The code keeps everything it was written with except where it stood. The cell states that now,
     * and an indent left on the paragraph would be counted a second time inside it.
     */
    private String written(String paragraph, int available, int indent, boolean inCell) {
        String content = EdgeSpacing.set(
            EdgeSpacing.set(INDENT.matcher(paragraph).replaceAll(""), "before", "0"), "after", "0"
        );
        return "<w:tbl><w:tblPr><w:tblW w:w=\"" + available + "\" w:type=\"dxa\" />"
            + alignment(indent, inCell) + borders() + "<w:tblLayout w:type=\"fixed\" />"
            + margins() + PLAIN_LOOK + "</w:tblPr><w:tblGrid><w:gridCol w:w=\"" + available
            + "\" /></w:tblGrid><w:tr><w:trPr><w:cantSplit w:val=\"0\" /></w:trPr><w:tc><w:tcPr><w:tcW w:w=\""
            + available + "\" w:type=\"dxa\" /><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"" + FILL
            + "\" /></w:tcPr>" + content + "</w:tc></w:tr></w:tbl>" + separator();
    }

    /*
     * Word positions a page-level table by the text inside it, so the margin of the cell is added to
     * the indent to put the edge of the box on the column the prose above it starts on. Inside a cell
     * the reduced width is aligned right, which supplies that offset without the page-level indent.
     */
    private static String alignment(int indent, boolean inCell) {
        if (indent == 0) {
            return "<w:jc w:val=\"center\" />";
        }
        return inCell ? "<w:jc w:val=\"right\" />"
            : "<w:jc w:val=\"left\" /><w:tblInd w:w=\"" + (indent + PADDING) + "\" w:type=\"dxa\" />";
    }

    private static String borders() {
        return "<w:tblBorders><w:top w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"" + RULE + "\" />"
            + "<w:left w:val=\"single\" w:sz=\"18\" w:space=\"0\" w:color=\"" + EDGE + "\" />"
            + "<w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"" + RULE + "\" />"
            + "<w:right w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"" + RULE + "\" />"
            + "</w:tblBorders>";
    }

    private static String margins() {
        return Stream.of("top", "left", "bottom", "right")
            .map(side -> "<w:" + side + " w:w=\"" + PADDING + "\" w:type=\"dxa\" />")
            .collect(Collectors.joining("", "<w:tblCellMar>", "</w:tblCellMar>"));
    }

    /*
     * A table states no room after itself, so the room a block of code was given is written as a line
     * of its own behind it.
     */
    private static String separator() {
        return "<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"120\""
            + " w:lineRule=\"exact\" /></w:pPr></w:p>";
    }
}
