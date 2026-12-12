package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;

/**
 * Every label of a block in a converted DOCX, set in the style the other labels of the document are
 * set in.
 *
 * <p>The label arrives as an ordinary paragraph of body text carrying the anchor that says it is a
 * label. Naming it a caption gives it the shared style used by tables and figures, so every
 * label of the document is sized and slanted alike rather than each kind of block being decided
 * separately.
 */
record CaptionedBlockLabels() implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = XmlRewrite.paragraphs();

    private static final XmlRewrite STYLE = new XmlRewrite("<w:pStyle w:val=\"[^\"]*\"\\s*/>");

    private static final String ANCHORED = "w:name=\"" + EmphasizedBlockLabels.ANCHOR;

    private static final String CAPTION = "<w:pStyle w:val=\"Caption\" />";

    @Override
    public String applied(String xml) {
        return PARAGRAPHS.in(xml, paragraph -> captioned(paragraph.group()));
    }

    /*
     * A label the writer gave a style of its own has that style written over. One the writer left
     * bare has properties opened for it, the style of a paragraph being the first thing those
     * properties may hold.
     */
    private static String captioned(String paragraph) {
        if (!paragraph.contains(ANCHORED)) {
            return paragraph;
        }
        return paragraph.contains("<w:pStyle ") ? STYLE.in(paragraph, _ -> CAPTION) : declared(paragraph);
    }

    private static String declared(String paragraph) {
        int opening = paragraph.indexOf('>') + 1;
        return paragraph.substring(0, opening) + "<w:pPr>" + CAPTION + "</w:pPr>" + paragraph.substring(opening);
    }
}
