package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every table of a converted DOCX, with equal air above and below it.
 *
 * <p>The gap over a table is whatever the paragraph before it asks for below itself, which is the
 * space the document as a whole hands out. The paragraph under a table asks for nothing above itself,
 * so a table hugs whatever follows it. Giving the paragraph on each side of a table the same space on
 * the side facing it makes the two gaps match.
 *
 * <p>A table with an anchor carries the marks of its bookmark beside it, and a mark is not a
 * paragraph: the paragraph across the marks is still the one facing the table, so it takes the gap
 * all the same.
 *
 * <p>Headings and table captions retain the spacing of their styles, and the record of a source has
 * a gap of its own settled elsewhere.
 */
public record SymmetricTableMargins() implements PartTransform {

    private static final String CHUNK = "<w:p\\b[^>]*>(?:(?!</w:p>).)*?</w:p>";

    private static final String MARKS = "(?:<w:bookmark(?:Start|End)\\b[^>]*/>\\s*)*";

    private static final Pattern ABOVE = Pattern.compile(
        "(?U)(" + CHUNK + ")(?=\\s*" + MARKS + "<w:tbl>)", Pattern.DOTALL
    );

    private static final Pattern BELOW = Pattern.compile(
        "(?U)(</w:tbl>\\s*" + MARKS + ")(" + CHUNK + ")", Pattern.DOTALL
    );

    private static final String HEADING = "w:pStyle w:val=\"Heading";

    private static final String OPENING = "<w:tbl>";

    private static final String GAP = "200";

    @Override
    public String applied(String xml) {
        return below(above(xml));
    }

    private static String above(String xml) {
        Matcher paragraphs = ABOVE.matcher(xml);
        StringBuilder built = new StringBuilder(xml.length());
        while (paragraphs.find()) {
            String paragraph = paragraphs.group(1);
            String written = paragraph.contains(HEADING) || paragraph.contains("w:pStyle w:val=\"TableCaption\"")
                || records(xml, paragraphs.end())
                    ? paragraph
                    : EdgeSpacing.set(paragraph, "after", GAP);
            paragraphs.appendReplacement(built, Matcher.quoteReplacement(written));
        }
        paragraphs.appendTail(built);
        return built.toString();
    }

    private static String below(String xml) {
        Matcher paragraphs = BELOW.matcher(xml);
        StringBuilder built = new StringBuilder(xml.length());
        while (paragraphs.find()) {
            paragraphs.appendReplacement(built, Matcher.quoteReplacement(spaced(xml, paragraphs)));
        }
        paragraphs.appendTail(built);
        return built.toString();
    }

    /*
     * The paragraph under one table, given over itself the space the paragraph above the table was
     * given under itself.
     */
    private static String spaced(String xml, MatchResult paragraphs) {
        String paragraph = paragraphs.group(2);
        int opened = xml.lastIndexOf(OPENING, paragraphs.start());
        boolean recorded = opened >= 0 && records(xml, opened);
        return paragraph.contains(HEADING) || recorded
            ? paragraphs.group()
            : paragraphs.group(1) + EdgeSpacing.set(paragraph, "before", GAP);
    }

    /*
     * Whether the table opening at the given place is the record of where a bibliography entry came
     * from, which is read from the properties the table opens with.
     */
    private static boolean records(String xml, int from) {
        int closed = xml.indexOf("</w:tblPr>", from);
        return closed >= 0 && xml.substring(from, closed).contains(WordTable.recordStyle());
    }
}
