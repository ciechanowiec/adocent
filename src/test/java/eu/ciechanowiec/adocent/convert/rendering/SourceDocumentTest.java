package eu.ciechanowiec.adocent.convert.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * DOCX proofing receives the document language rather than the reference template's default.
 */
class SourceDocumentTest {

    private static final String SOURCE = "= Document\n\nText.\n";

    @Test
    void namesThePolishProofingLocaleForAPolishFilename(@TempDir Path root) {
        SafePath input = ConvertWorkspace.at(root).written("document.pl.adoc", SOURCE);
        assertEquals("pl-PL", new SourceDocument(input).languageTag());
    }

    @Test
    void carriesAConfiguredPolishLanguageWithoutRequiringAFilenameSuffix(@TempDir Path root) {
        SafePath input = ConvertWorkspace.at(root).written("document.adoc", SOURCE);
        assertEquals("pl-PL", new SourceDocument(input, Language.POLISH).languageTag());
        assertEquals("en-US", new SourceDocument(input, Language.ENGLISH).languageTag());
    }
}
