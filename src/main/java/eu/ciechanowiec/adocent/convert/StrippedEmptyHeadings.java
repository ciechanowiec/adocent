package eu.ciechanowiec.adocent.convert;

import java.util.regex.Pattern;

/**
 * Every heading of a converted DOCX that says nothing, dropped.
 *
 * <p>A document written as a book wraps whatever stands between its title and its first chapter in a
 * section whose own title is empty, and the converter renders that empty title as a heading. The
 * numbering of {@link HeadingNumbering} then gives the empty heading a number of its own and every
 * chapter after it is counted one too far.
 */
record StrippedEmptyHeadings() implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite("(?U)<w:p\\b[^>]*>.*?</w:p>");

    private static final Pattern HEADING = Pattern.compile("<w:pStyle w:val=\"Heading[1-6]\"");

    @Override
    public String applied(String xml) {
        return PARAGRAPHS.in(xml, paragraph -> kept(paragraph.group()));
    }

    private static String kept(String paragraph) {
        if (!HEADING.matcher(paragraph).find() || WordRun.speaks(paragraph)) {
            return paragraph;
        }
        return "";
    }
}
