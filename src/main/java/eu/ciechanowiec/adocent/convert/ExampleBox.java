package eu.ciechanowiec.adocent.convert;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * An editable example enclosure with explicit geometry and no fixed row height.
 *
 * <p>Tables already inside the example have been fitted to the original containing width. Their
 * absolute geometry shrinks proportionally to leave room for the enclosure's padding. Code and
 * images are fitted afterwards, when their actual containing cells exist.
 *
 * @param role   the source role's colors
 * @param width  the available width in twentieths of a point
 * @param indent the text column of the paragraph the example continues
 * @param inCell whether the box is positioned inside an existing cell
 */
record ExampleBox(ExampleRole role, int width, int indent, boolean inCell) {

    private static final int PADDING = 180;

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
     * formatting and makes the entire single-row example bold, although its runs declare no bold.
     */
    private static final String PLAIN_LOOK = "<w:tblLook w:val=\"0600\" w:firstRow=\"0\" w:lastRow=\"0\""
        + " w:firstColumn=\"0\" w:lastColumn=\"0\" w:noHBand=\"1\" w:noVBand=\"1\" />";

    ExampleBox(ExampleRole role, int width) {
        this(role, width, 0, false);
    }

    /**
     * Encloses the original Word content without rewriting its text or relationships.
     *
     * @param content the converted example body
     * @return a single-cell enclosure followed by a separating paragraph
     */
    String around(String content) {
        int available = this.width() - this.indent();
        int padding = Math.min(PADDING, available / 4);
        int inner = available - 2 * padding;
        String fitted = TABLE_PROPERTIES.in(
            WIDTHS.in(
                new ExampleIndent(this.indent()).applied(content),
                value -> value.group().contains("w:type=\"pct\"") ? value.group()
                    : value.group(1) + Long.parseLong(value.group(2)) * inner / available + value.group(3)
            ), properties -> centered(properties.group())
        );
        return "<w:tbl><w:tblPr><w:tblW w:w=\"" + available + "\" w:type=\"dxa\" />"
            + this.alignment(padding)
            + this.borders() + "<w:tblLayout w:type=\"fixed\" />"
            + margins(padding) + PLAIN_LOOK + "</w:tblPr><w:tblGrid><w:gridCol w:w=\"" + available
            + "\" /></w:tblGrid><w:tr><w:trPr><w:cantSplit w:val=\"0\" /></w:trPr><w:tc><w:tcPr><w:tcW w:w=\""
            + available
            + "\" w:type=\"dxa\" /><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\""
            + this.role().background() + "\" /></w:tcPr>"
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
            .map(
                side -> "<w:" + side + " w:val=\"single\" w:sz=\"6\" w:color=\""
                    + this.role().border() + "\" />"
            ).collect(Collectors.joining("", "<w:tblBorders>", "</w:tblBorders>"));
    }

    private static String margins(int padding) {
        return Stream.of("top", "left", "bottom", "right")
            .map(side -> "<w:" + side + " w:w=\"" + padding + "\" w:type=\"dxa\" />")
            .collect(Collectors.joining("", "<w:tblCellMar>", "</w:tblCellMar>"));
    }

    private static String ending(String content) {
        return content.stripTrailing().endsWith(PARAGRAPH_END) ? "" : separator("20");
    }

    private static String separator(String height) {
        return "<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"" + height + "\""
            + " w:lineRule=\"exact\" /></w:pPr></w:p>";
    }
}
