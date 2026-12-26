package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Internal bookmark identifiers change together while their names, ranges and text remain intact.
 */
class ConsecutiveBookmarksTest {

    @Test
    void compactsSparseNestedRangesAndLeavesHyperlinkNamesUnchanged() {
        String original = "<w:bookmarkStart w:id=\"53\" w:name=\"etap-mvp\" />"
            + "<w:r><w:t>Keep this sentence.</w:t></w:r>"
            + "<w:bookmarkStart w:name=\"second\" w:id=\"55\" />"
            + "<w:bookmarkEnd w:id=\"55\" /><w:bookmarkEnd w:id=\"53\" />"
            + "<w:hyperlink w:anchor=\"etap-mvp\" />";
        String expected = original.replace("w:id=\"53\"", "w:id=\"0\"").replace("w:id=\"55\"", "w:id=\"1\"");
        String result = new ConsecutiveBookmarks().applied(original);
        assertEquals(expected, result);
        assertEquals(result, new ConsecutiveBookmarks().applied(result));
    }

    @Test
    void keepsUnpairedMarkersDistinctInsteadOfAttachingThemToAnotherRange() {
        String original = "<w:bookmarkEnd w:id=\"8\" /><w:bookmarkStart w:id=\"0\" w:name=\"anchor\" />"
            + "<w:bookmarkEnd w:id=\"0\" />";
        assertEquals(
            "<w:bookmarkEnd w:id=\"0\" /><w:bookmarkStart w:id=\"1\" w:name=\"anchor\" />"
                + "<w:bookmarkEnd w:id=\"1\" />",
            new ConsecutiveBookmarks().applied(original)
        );
    }

    @Test
    void leavesPartsWithoutBookmarkIdentifiersUnchanged() {
        String original = "<w:p><w:r><w:t>Text with w:id=\"53\".</w:t></w:r></w:p>";
        assertEquals(original, new ConsecutiveBookmarks().applied(original));
    }

    @Test
    void keepsFootnoteIdentifiersInTheirSeparateNamespace() {
        String original = "<w:bookmarkStart w:id=\"53\" w:name=\"anchor\" /><w:bookmarkEnd w:id=\"53\" />"
            + "<w:footnoteReference w:id=\"53\" />";
        assertEquals(
            "<w:bookmarkStart w:id=\"0\" w:name=\"anchor\" /><w:bookmarkEnd w:id=\"0\" />"
                + "<w:footnoteReference w:id=\"53\" />",
            new ConsecutiveBookmarks().applied(original)
        );
    }
}
