package eu.ciechanowiec.adocent.convert.docx.code;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Pattern;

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
 * The containing table is read before its paragraphs, so source records keep their original runs.
 *
 * @param onlyLinks whether unlinked code retains the formatting of the incoming archive, as it does
 *                  in notes
 */
public record EnclosedCodeSpans(boolean onlyLinks) implements PartTransform {

    private static final XmlRewrite BLOCKS = new XmlRewrite(
        WordTable.tables().pattern() + "|" + WordTable.paragraphs().pattern()
    );

    private static final XmlRewrite PARAGRAPHS = XmlRewrite.paragraphs();

    private static final XmlRewrite RUNS = new XmlRewrite("(?U)<w:r\\b[^>]*>.*?</w:r>");

    private static final XmlRewrite LINKS = new XmlRewrite("(?U)<w:hyperlink\\b[^>]*>.*?</w:hyperlink>");

    private static final Pattern UNDERLINE = Pattern.compile("(?U)<w:u\\b[^>]*/>");

    private static final String BLOCK = "w:val=\"SourceCode\"";

    private static final String SPAN = "w:val=\"VerbatimChar\"";

    private static final Pattern HEADING = Pattern.compile("<w:pStyle w:val=\"Heading\\d\"");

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
        <w:bdr w:val="single" w:sz="4" w:space="0" w:color="B4C1D4" />""";

    private static final String LINK_CHIP = """
        <w:color w:val="1B3A6B" />\
        <w:u w:val="none" />\
        <w:bdr w:val="single" w:sz="8" w:space="0" w:color="1B3A6B" />""";

    /*
     * Word fills a run over the whole height of its line, while the frame keeps to the height of the run.
     * The letters of a heading are larger than the code between them, so the fill would stand out above
     * the frame there, and a heading gets the frame alone.
     */
    private static final String FILL = "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"F3F6FB\" />";

    /**
     * Draws every code span of the document as a chip, linked or not.
     */
    public EnclosedCodeSpans() {
        this(false);
    }

    @Override
    public String applied(String xml) {
        return BLOCKS.in(
            xml, block -> WordTable.records(block.group()) ? block.group() : this.markedBlock(block.group())
        );
    }

    private String markedBlock(String block) {
        String marked = PARAGRAPHS.in(block, paragraph -> this.marked(paragraph.group()));
        return block.startsWith("<w:tbl>")
            ? PARAGRAPHS.in(
                marked,
                paragraph -> paragraph.group().contains(LINK_CHIP)
                    ? new CodeLinkSpacing().applied(paragraph.group()) : paragraph.group()
            )
            : marked;
    }

    /*
     * A paragraph of code is left alone, the block around it carrying the mark instead.
     */
    private String marked(String paragraph) {
        if (paragraph.contains(BLOCK)) {
            return paragraph;
        }
        String fill = HEADING.matcher(paragraph).find() ? "" : FILL;
        String linked = LINKS.in(
            paragraph, link -> RUNS.in(link.group(), run -> drawn(run.group(), LINK_CHIP + fill))
        );
        return this.onlyLinks() ? linked : RUNS.in(linked, run -> drawn(run.group(), CHIP + fill));
    }

    private static String drawn(String run, String chip) {
        if (!run.contains(SPAN) || run.contains(DRAWN)) {
            return run;
        }
        String undecorated = chip.startsWith(LINK_CHIP) ? UNDERLINE.matcher(run).replaceAll("") : run;
        return XmlRewrite.once(undecorated, CLOSING, chip + CLOSING);
    }
}
