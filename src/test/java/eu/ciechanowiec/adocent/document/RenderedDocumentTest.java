package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.engine.RenderedDocument;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The rendering drops the markup and what a renderer sets aside, and a document is rendered once
 * however many readings ask for it.
 */
class RenderedDocumentTest {

    private static final String PROSE = """
        = Title

        A paragraph with `a monospaced span` and *emphasis* in it.

        ----
        a listing nobody reads as prose
        ----
        """;

    @Test
    void dropsTheTagsAndKeepsTheProse(@TempDir Path workspace) {
        String shown = new RenderedDocument(new Fixtures(workspace).sources(PROSE)).visible();
        assertTrue(shown.contains("A paragraph with"));
        assertTrue(shown.contains("emphasis"));
        assertFalse(shown.contains("<p>"));
        assertFalse(shown.contains("<strong>"));
    }

    @Test
    void dropsWhatTheRendererSetsAsideToBeShownLiterally(@TempDir Path workspace) {
        String shown = new RenderedDocument(new Fixtures(workspace).sources(PROSE)).visible();
        assertFalse(shown.contains("monospaced"));
        assertFalse(shown.contains("nobody reads"));
    }

    @Test
    void rendersADocumentOnceForEveryReadingOfIt(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources(PROSE);
        assertSame(rendering(source), rendering(source));
    }

    /*
     * The rendering as the one object it is, which is what two readings of one document share.
     */
    private static Object rendering(DocumentSource source) {
        return new RenderedDocument(source).visible();
    }
}
