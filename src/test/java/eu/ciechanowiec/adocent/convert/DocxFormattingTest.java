package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the formatting of a DOCX makes of a rendering Pandoc wrote.
 *
 * <p>Two archives kept beside this test settle what the formatting owes: one is what Pandoc rendered
 * from the fixture document, the other is the formatted document that rendering is due to become.
 * Formatting the first has to give the second, part for part and byte for byte.
 *
 * <p>The fixture document is written so the rendering carries something for every correction the
 * formatting makes: a byline with an address, a heading with no text, lists nested three deep, a
 * table of its own and a table inside a list item, a picture inside a list item and a picture beside
 * one, a source block, a record list, a citation reused from an earlier one, and a cross-reference
 * that keeps one bookmark alive.
 */
class DocxFormattingTest {

    private static final String RENDERED = "pandoc.docx";

    private static final String FORMATTED = "formatted.docx";

    @Test
    void formatsTheRenderingIntoTheExpectedArchive(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Path formatted = workspace.carried(RENDERED).value();
        ArchiveParts expected = new ArchiveParts(workspace.carried(FORMATTED).value());
        new DocxFormatting(formatted).applied();
        assertEquals(List.of(), expected.differingFrom(new ArchiveParts(formatted)));
    }

    @Test
    void carriesEveryPartTheExpectedArchiveCarries(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Path formatted = workspace.carried(RENDERED).value();
        ArchiveParts expected = new ArchiveParts(workspace.carried(FORMATTED).value());
        new DocxFormatting(formatted).applied();
        assertEquals(expected.all().keySet(), new ArchiveParts(formatted).all().keySet());
    }
}
