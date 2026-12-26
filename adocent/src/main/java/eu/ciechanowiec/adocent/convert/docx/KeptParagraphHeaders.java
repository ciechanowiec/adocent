package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;

/**
 * Every paragraph header of a converted DOCX, kept on the page its body opens on.
 *
 * <p>A numbered item whose whole text is bold heads the item under it, and a word processor is free
 * to break a page between the two, which leaves the header alone at the foot of one page. Asking a
 * word processor to keep such a paragraph with the paragraph after it moves the header instead.
 */
record KeptParagraphHeaders() implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = XmlRewrite.paragraphs();

    private static final String KEEPING = "<w:keepNext";

    private static final String KEPT = "<w:keepNext />";

    @Override
    public String applied(String xml) {
        return PARAGRAPHS.in(xml, paragraph -> kept(paragraph.group()));
    }

    /*
     * A paragraph qualifies where it is numbered, says something, says all of it in bold, and does
     * not already ask to be kept.
     */
    private static String kept(String paragraph) {
        return qualifies(paragraph) && bold(paragraph)
            ? ParagraphProperties.opening(paragraph, KEPT)
            : paragraph;
    }

    /*
     * Everything a paragraph has to be before the boldness of it is worth reading.
     */
    private static boolean qualifies(String paragraph) {
        return !paragraph.contains(KEEPING) && WordRun.speaks(paragraph)
            && ParagraphProperties.in(paragraph)
                .filter(properties -> properties.contains("<w:numPr>"))
                .isPresent();
    }

    private static boolean bold(String paragraph) {
        return WordRun.runs().matcher(paragraph).results()
            .filter(run -> WordRun.speaks(run.group()))
            .allMatch(run -> run.group().contains("<w:b"));
    }
}
