package eu.ciechanowiec.adocent.convert.docx.box;

import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The editable enclosure of a boxed block, with explicit geometry and no fixed row height.
 *
 * <p>Tables already inside the block have been fitted to the original containing width. Their
 * absolute geometry shrinks proportionally to leave room for the enclosure's padding. Code and
 * images are fitted afterwards, when their actual containing cells exist.
 *
 * <p>A ruled box keeps its padding beside the line it is read from and gives the other edges, which
 * carry no line, only the little room that lets the line reach past the first and last lines of text.
 *
 * @param look   how the box is drawn
 * @param width  the available width in twentieths of a point
 * @param indent the text column of the paragraph the block continues
 * @param inCell whether the box is positioned inside an existing cell
 */
public record BlockBox(BoxLook look, int width, int indent, boolean inCell) {

    private static final int PADDING = 180;

    /*
     * The room above and below the text of a ruled box, in twentieths of a point.
     */
    private static final int RULED_EDGE = 60;

    /*
     * The width of the line of a ruled box and of an enclosed one, in eighths of a point.
     */
    private static final String RULE = "16";

    private static final String LINE = "6";

    private static final XmlRewrite WIDTHS = new XmlRewrite(
        "(?U)(<w:(?:tblW|tcW|tblInd|gridCol)\\b[^>]*\\bw:w=\")(\\d+)(\"[^>]*/>)"
    );

    private static final XmlRewrite TABLE_PROPERTIES = new XmlRewrite("<w:tblPr>.*?</w:tblPr>");

    private static final XmlRewrite TABLE_WIDTH = new XmlRewrite("(?U)<w:tblW\\b[^>]*/>");

    private static final String CENTERED = "<w:jc w:val=\"center\" />";

    private static final String RIGHT_ALIGNED = "<w:jc w:val=\"right\" />";

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite(WordTable.paragraphs().pattern());

    private static final Pattern KEEP_NEXT = Pattern.compile("(?U)<w:keepNext\\b[^>]*/>");

    private static final String KEEP_LINES = "<w:keepLines />";

    private static final String PARAGRAPH_START = "<w:p>";

    private static final String PARAGRAPH_END = "</w:p>";

    /*
     * A box has no header row or column. Word otherwise inherits the reference table's header
     * formatting and makes the entire single-row box bold, although its runs declare no bold.
     */
    private static final String PLAIN_LOOK = "<w:tblLook w:val=\"0600\" w:firstRow=\"0\" w:lastRow=\"0\""
        + " w:firstColumn=\"0\" w:lastColumn=\"0\" w:noHBand=\"1\" w:noVBand=\"1\" />";

    /**
     * Encloses a block at the text column, outside any existing cell.
     *
     * @param look  how the box is drawn
     * @param width the available width in twentieths of a point
     */
    public BlockBox(BoxLook look, int width) {
        this(look, width, 0, false);
    }

    /**
     * Encloses the original Word content without rewriting its text or relationships.
     *
     * @param content the converted body of the block
     * @return a single-cell enclosure followed by a separating paragraph
     */
    public String around(String content) {
        int available = this.width() - this.indent();
        int padding = Math.min(PADDING, available / 4);
        int inner = available - padding - this.trailing(padding);
        String fitted = TABLE_PROPERTIES.in(
            WIDTHS.in(
                new BoxOpening(this.look()).applied(new BoxIndent(this.indent()).applied(content)),
                value -> value.group().contains("w:type=\"pct\"") ? value.group()
                    : value.group(1) + Long.parseLong(value.group(2)) * inner / available + value.group(3)
            ), properties -> centered(properties.group())
        );
        return "<w:tbl><w:tblPr><w:tblW w:w=\"" + available + "\" w:type=\"dxa\" />"
            + this.alignment(padding)
            + this.borders() + "<w:tblLayout w:type=\"fixed\" />"
            + this.margins(padding) + PLAIN_LOOK + "</w:tblPr><w:tblGrid><w:gridCol w:w=\"" + available
            + "\" /></w:tblGrid><w:tr><w:trPr><w:cantSplit w:val=\"0\" /></w:trPr><w:tc><w:tcPr><w:tcW w:w=\""
            + available
            + "\" w:type=\"dxa\" />" + this.shading() + "</w:tcPr>"
            + PARAGRAPHS.in(spaced(fitted), paragraph -> kept(paragraph.group())) + ending(fitted)
            + "</w:tc></w:tr></w:tbl>" + separator("120");
    }

    /*
     * Word positions a page-level table relative to its text, so the cell margin must be included
     * in its indent to put the colored border at the parent column. Within a cell, right alignment
     * of the reduced width supplies that offset without the page-level margin adjustment.
     */
    private String alignment(int padding) {
        if (this.indent() == 0) {
            return CENTERED;
        }
        return this.inCell() ? RIGHT_ALIGNED
            : "<w:jc w:val=\"left\" /><w:tblInd w:w=\"" + (this.indent() + padding) + "\" w:type=\"dxa\" />";
    }

    private static String centered(String properties) {
        String cleared = properties.replaceAll("(?U)<w:(?:tblInd|jc)\\b[^>]*/>", "");
        return TABLE_WIDTH.in(cleared, width -> width.group() + CENTERED);
    }

    private static String kept(String paragraph) {
        return WordRun.speaks(paragraph) ? pagination(paragraph) : paragraph;
    }

    /*
     * Pagination properties precede spacing. Reinsert them together so adding edge spacing to a
     * caption or previously boxed paragraph cannot leave its properties out of schema order.
     */
    private static String pagination(String paragraph) {
        if (ParagraphProperties.in(paragraph).isEmpty()) {
            int opening = paragraph.indexOf('>') + 1;
            return paragraph.substring(0, opening) + "<w:pPr>" + KEEP_LINES + "</w:pPr>"
                + paragraph.substring(opening);
        }
        Matcher next = KEEP_NEXT.matcher(paragraph);
        String leading = next.find() ? next.group() : "";
        String cleared = paragraph.replaceAll("(?U)<w:(?:keepNext|keepLines)\\b[^>]*/>", "");
        return ParagraphProperties.opening(cleared, leading + KEEP_LINES);
    }

    private static String spaced(String content) {
        List<MatchResult> paragraphs = WordTable.paragraphs().matcher(content).results().toList();
        String written = content;
        if (!paragraphs.isEmpty() && content.stripTrailing().endsWith(PARAGRAPH_END)) {
            MatchResult last = paragraphs.getLast();
            written = content.substring(0, last.start()) + EdgeSpacing.set(last.group(), "after", "0")
                + content.substring(last.end());
        }
        if (!paragraphs.isEmpty() && content.stripLeading().startsWith(PARAGRAPH_START)) {
            MatchResult first = WordTable.paragraphs().matcher(written).results().findFirst().orElseThrow();
            written = written.substring(0, first.start()) + EdgeSpacing.set(first.group(), "before", "0")
                + written.substring(first.end());
        }
        return written;
    }

    private String borders() {
        return Stream.of("top", "left", "bottom", "right")
            .map(side -> "<w:" + side + this.line(side) + " />")
            .collect(Collectors.joining("", "<w:tblBorders>", "</w:tblBorders>"));
    }

    /*
     * A ruled box draws its line down the edge it is read from and states that the other edges carry
     * none, so that no table style the reference document defines can draw one there.
     */
    private String line(String side) {
        boolean ruled = this.look().ruled();
        String drawn = " w:val=\"single\" w:sz=\"" + (ruled ? RULE : LINE) + "\" w:color=\"" + this.look().color()
            + "\"";
        return !ruled || "left".equals(side) ? drawn : " w:val=\"nil\"";
    }

    private String margins(int padding) {
        int vertical = this.look().ruled() ? Math.min(RULED_EDGE, padding) : padding;
        return "<w:tblCellMar><w:top w:w=\"" + vertical + "\" w:type=\"dxa\" /><w:left w:w=\"" + padding
            + "\" w:type=\"dxa\" /><w:bottom w:w=\"" + vertical + "\" w:type=\"dxa\" /><w:right w:w=\""
            + this.trailing(padding) + "\" w:type=\"dxa\" /></w:tblCellMar>";
    }

    private int trailing(int padding) {
        return this.look().ruled() ? 0 : padding;
    }

    private String shading() {
        return this.look().fill()
            .map(fill -> "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"" + fill + "\" />")
            .orElse("");
    }

    private static String ending(String content) {
        return content.stripTrailing().endsWith(PARAGRAPH_END) ? "" : separator("20");
    }

    private static String separator(String height) {
        return "<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"" + height + "\""
            + " w:lineRule=\"exact\" /></w:pPr></w:p>";
    }
}
