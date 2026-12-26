package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * A paragraph the intermediate anchored as the label of a block is named a caption, whatever the
 * writer named it, and nothing else is touched.
 */
class CaptionedBlockLabelsTest {

    private static final CaptionedBlockLabels LABELS = new CaptionedBlockLabels();

    private static final String ANCHOR = "<w:bookmarkStart w:id=\"9\" w:name=\"%s1\" />%s"
        .formatted(EmphasizedBlockLabels.ANCHOR, "<w:bookmarkEnd w:id=\"9\" />");

    private static final String RUN = "<w:r><w:rPr><w:i /></w:rPr><w:t>Listing label</w:t></w:r>";

    @Test
    void namesAnAnchoredLabelACaptionInPlaceOfTheStyleTheWriterGaveIt() {
        String paragraph = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>" + ANCHOR + RUN + "</w:p>";
        String captioned = LABELS.applied(paragraph);
        assertTrue(captioned.contains("<w:pStyle w:val=\"Caption\" />"), captioned);
        assertFalse(captioned.contains("FirstParagraph"), captioned);
    }

    @Test
    void namesAnAnchoredLabelACaptionWhereTheWriterGaveItNoStyle() {
        String paragraph = "<w:p>" + ANCHOR + RUN + "</w:p>";
        String captioned = LABELS.applied(paragraph);
        assertTrue(captioned.contains("<w:pStyle w:val=\"Caption\" />"), captioned);
    }

    @Test
    void leavesAParagraphThatCarriesNoSuchAnchor() {
        String paragraph = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>"
            + "<w:r><w:t>Ordinary prose</w:t></w:r></w:p>";
        assertEquals(paragraph, LABELS.applied(paragraph));
    }

    @Test
    void leavesAParagraphAnchoredForSomethingElse() {
        String paragraph = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>"
            + "<w:bookmarkStart w:id=\"3\" w:name=\"adocentbox1\" /><w:bookmarkEnd w:id=\"3\" />"
            + "<w:r><w:t>An example boundary</w:t></w:r></w:p>";
        assertEquals(paragraph, LABELS.applied(paragraph));
    }
}
