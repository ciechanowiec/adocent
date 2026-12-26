package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.numbering.HeadingNumbering;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The table of contents of a converted DOCX, written out rather than left for a word processor.
 *
 * <p>The converter writes the table as a field with no result, which a word processor fills only when
 * it updates the fields of a document, so every reader that never does shows an empty table. Each
 * heading the table lists is therefore given a hidden anchor, and the result of the field is written
 * as one entry for each of those headings, linked to its anchor and numbered the way {@link
 * HeadingNumbering} numbers it. Page numbers belong to a laid-out page, which a conversion never sees,
 * so a word processor adds them when its reader updates the table. The converter marks the field for
 * updating, and a word processor answers that mark by asking, every time the document opens, whether
 * to update fields that may refer to other files. The mark is therefore taken off. The body starts on
 * the page after the table, as it does in the PDF, through the same break a page break in the source
 * is written as.
 *
 * <p>A heading that says nothing is passed over, because it is dropped before the document ships. A
 * heading is numbered only where its style is bound to the heading numbering, since a reference
 * document of the author's own may bind none. The title above the table is a heading too, by its
 * style, and is kept out of that numbering wherever its style would put it.
 *
 * @param styles the styles part of the archive, which binds the heading styles to their numbering
 */
record FilledContents(String styles) implements PartTransform {

    private static final int LEVELS = 5;

    private static final XmlRewrite FIELD = new XmlRewrite(
        "<w:p>\\s*<w:r>\\s*(<w:fldChar w:fldCharType=\"begin\"[^>]*/>\\s*"
            + "<w:instrText[^>]*>\\s*TOC [^<]*</w:instrText>\\s*<w:fldChar w:fldCharType=\"separate\"\\s*/>)"
            + "\\s*<w:fldChar w:fldCharType=\"end\"\\s*/>\\s*</w:r>\\s*</w:p>"
    );

    private static final XmlRewrite BLOCKS = new XmlRewrite("<w:sdt>.*?</w:sdt>");

    private static final String GALLERY = "<w:docPartGallery w:val=\"Table of Contents\"";

    private static final String BREAK = "<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"20\""
        + " w:lineRule=\"exact\" /></w:pPr><w:r><w:br w:type=\"page\" /></w:r></w:p>";

    private static final XmlRewrite PARAGRAPHS = XmlRewrite.paragraphs();

    private static final Pattern HEADING = Pattern.compile("<w:pStyle w:val=\"Heading([1-5])\"\\s*/>");

    private static final XmlRewrite TITLE = new XmlRewrite(
        "(<w:pStyle w:val=\"TOCHeading\"\\s*/>)(?!\\s*<w:numPr>)"
    );

    private static final Pattern BOOKMARKS = Pattern.compile("<w:bookmarkStart w:id=\"(\\d+)\"");

    private static final String PROPERTIES_CLOSING = "</w:pPr>";

    private static final String CLOSING = "</w:p>";

    private static final String MARK = " w:dirty=\"true\"";

    private static final String NUMBERED = "<w:numId w:val=\"" + HeadingNumbering.NUM_ID + "\"";

    private static final String TEXT = "<w:r><w:t xml:space=\"preserve\">";

    private static final String TEXT_CLOSING = "</w:t></w:r>";

    @Override
    public String applied(String xml) {
        String untitled = TITLE.in(
            xml, title -> title.group(1) + "<w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"0\" /></w:numPr>"
        );
        return FIELD.pattern().matcher(untitled).find() ? this.contents(untitled) : untitled;
    }

    /*
     * A document with no heading to list keeps its empty field, which no longer asks to be updated.
     */
    private String contents(String xml) {
        List<Entry> entries = new ArrayList<>();
        String anchored = this.anchored(xml, entries);
        return entries.isEmpty()
            ? FIELD.in(xml, empty -> empty.group().replace(MARK, ""))
            : paged(FIELD.in(anchored, empty -> filled(empty.group(1).replace(MARK, ""), entries)));
    }

    private static String paged(String xml) {
        return BLOCKS.in(xml, block -> block.group().contains(GALLERY) ? block.group() + BREAK : block.group());
    }

    /*
     * Anchors every heading the table lists and records the entry each one is listed under. The
     * anchors are numbered after every anchor the document already carries, so that no two share one.
     */
    private String anchored(String xml, List<Entry> entries) {
        int first = BOOKMARKS.matcher(xml).results()
            .mapToInt(bookmark -> Integer.parseInt(bookmark.group(1)))
            .max()
            .orElse(-1) + 1;
        int[] counters = new int[LEVELS];
        return PARAGRAPHS.in(
            xml, paragraph -> {
                Matcher heading = HEADING.matcher(paragraph.group());
                if (!heading.find() || !WordRun.speaks(paragraph.group())) {
                    return paragraph.group();
                }
                int level = Integer.parseInt(heading.group(1));
                counters[level - 1]++;
                Arrays.fill(counters, level, LEVELS, 0);
                int identifier = first + entries.size();
                String name = "_Toc%d".formatted(entries.size() + 1);
                entries.add(
                    new Entry(level, this.number(level, counters), WordRun.text(paragraph.group()), name)
                );
                return bookmarked(paragraph.group(), identifier, name);
            }
        );
    }

    private String number(int level, int... counters) {
        Matcher style = Pattern.compile(
            "<w:style [^>]*w:styleId=\"Heading%d\"[^>]*>.*?</w:style>".formatted(level), Pattern.DOTALL
        ).matcher(this.styles());
        if (!style.find() || !style.group().contains(NUMBERED)) {
            return "";
        }
        return IntStream.range(0, level)
            .mapToObj(component -> Integer.toString(counters[component]))
            .collect(Collectors.joining(".", "", "."));
    }

    /*
     * A heading names its style in its properties, so a heading always has properties to follow.
     */
    private static String bookmarked(String paragraph, int identifier, String name) {
        int opening = paragraph.indexOf(PROPERTIES_CLOSING) + PROPERTIES_CLOSING.length();
        int closing = paragraph.lastIndexOf(CLOSING);
        return paragraph.substring(0, opening)
            + "<w:bookmarkStart w:id=\"" + identifier + "\" w:name=\"" + name + "\" />"
            + paragraph.substring(opening, closing)
            + "<w:bookmarkEnd w:id=\"" + identifier + "\" />" + CLOSING;
    }

    /*
     * The field opens in the first entry and closes in the last, which is where a word processor
     * itself writes the result of a table of contents.
     */
    private static String filled(String opening, List<Entry> entries) {
        String lines = entries.stream().map(Entry::written).collect(Collectors.joining());
        int first = lines.indexOf(PROPERTIES_CLOSING) + PROPERTIES_CLOSING.length();
        int last = lines.lastIndexOf(CLOSING);
        return lines.substring(0, first) + "<w:r>" + opening + "</w:r>" + lines.substring(first, last)
            + "<w:r><w:fldChar w:fldCharType=\"end\" /></w:r>" + CLOSING;
    }

    /**
     * One line of the table of contents.
     *
     * @param level  the depth of the heading, from one
     * @param number the number the heading is drawn with, or nothing when it is drawn without one
     * @param title  what the heading says, as the part writes it
     * @param anchor the anchor of the heading
     */
    private record Entry(int level, String number, String title, String anchor) {

        /*
         * The number and the title are one link, so that either of them leads to the heading.
         */
        String written() {
            String numbered = this.number().isEmpty() ? "" : TEXT + this.number() + TEXT_CLOSING
                + "<w:r><w:tab /></w:r>";
            return "<w:p><w:pPr><w:pStyle w:val=\"TOC%d\" /></w:pPr>".formatted(this.level())
                + "<w:hyperlink w:anchor=\""
                + this.anchor() + "\" w:history=\"1\">" + numbered + TEXT + this.title() + TEXT_CLOSING
                + "</w:hyperlink>" + CLOSING;
        }
    }
}
