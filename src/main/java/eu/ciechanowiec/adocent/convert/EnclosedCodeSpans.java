package eu.ciechanowiec.adocent.convert;

/**
 * Every code span of a converted DOCX, drawn as the chip the other two formats draw.
 *
 * <p>A span of code inside a sentence is marked on the page by its own ink, a pale fill and a frame
 * around it, which is what tells a reader that the words are quoted from somewhere a sentence cannot
 * reach. The converter writes nothing but the monospaced face, so in a word processor the span reads
 * as a change of typeface in the middle of a line and nothing more.
 *
 * <p>The mark is written onto the spans rather than into the style they share, because a code block
 * is written in that same style: drawing the chip there would put a frame around every run of every
 * block and fill it with the colour that belongs to a span. A paragraph of code is therefore passed
 * over, the block around it carrying its own enclosure already.
 *
 * <p>The mark closes the properties of a run, which is where the ink, the frame and the fill of one
 * are written in the order the format reads them.
 *
 * <p>The record of where a bibliography entry came from is passed over as well. A record is a column
 * of paths and digests rather than a sentence with a span quoted into it, so a frame around each of
 * them reads as a grid of boxes, and two records set one under the other bring their frames together.
 * The mark is withdrawn from a record rather than withheld from it, because whether a paragraph
 * stands inside one is known of the table around it and not of the paragraph.
 */
record EnclosedCodeSpans() implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite("<w:p\\b[^>]*>.*?</w:p>");

    private static final XmlRewrite RUNS = new XmlRewrite("<w:r\\b[^>]*>.*?</w:r>");

    private static final XmlRewrite TABLES = new XmlRewrite(WordTable.tables().pattern());

    private static final String BLOCK = "w:val=\"SourceCode\"";

    private static final String SPAN = "w:val=\"VerbatimChar\"";

    private static final String DRAWN = "<w:bdr ";

    private static final String CLOSING = "</w:rPr>";

    /*
     * The ink, the frame and the fill of a chip. A border width is given in eighths of a point, so
     * the hairline the stylesheet draws is four of them, and the air between the words and that
     * hairline is given in whole points, and none is asked for. The fill of a run covers the words and
     * stops there: it does not reach into air held between the words and the frame, so air there is
     * drawn as a band of paper between the fill and the line around it, and the chip reads as a box
     * with something smaller inside it rather than as one object. The frame is therefore drawn on the
     * edge of the fill, which is where the page draws it, the page filling its padding too.
     */
    private static final String CHIP = """
        <w:color w:val="1B3A6B" />\
        <w:bdr w:val="single" w:sz="4" w:space="0" w:color="B4C1D4" />\
        <w:shd w:val="clear" w:color="auto" w:fill="F3F6FB" />""";

    @Override
    public String applied(String xml) {
        String marked = PARAGRAPHS.in(xml, paragraph -> marked(paragraph.group()));
        return TABLES.in(
            marked, table -> WordTable.records(table.group()) ? table.group().replace(CHIP, "") : table.group()
        );
    }

    /*
     * A paragraph of code is left alone, the block around it carrying the mark instead.
     */
    private static String marked(String paragraph) {
        return paragraph.contains(BLOCK) ? paragraph : RUNS.in(paragraph, run -> drawn(run.group()));
    }

    private static String drawn(String run) {
        return run.contains(SPAN) && !run.contains(DRAWN)
            ? XmlRewrite.once(run, CLOSING, CHIP + CLOSING)
            : run;
    }
}
