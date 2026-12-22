package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An address ending in a placeholder reads the same in every output format, in prose and in code.
 */
class PlaceholderAddressTest {

    private static final String DOCUMENT = """
        = Sample

        == Part

        Open https://example.com/items/<id> first.

        Run `see https://example.com/lines/<id>` next.
        """;

    private static final String PROSE = "Open https://example.com/items/<id> first.";

    private static final String CODE = "Run see https://example.com/lines/<id> next.";

    @Test
    @SneakyThrows
    void showsTheAddressAsWrittenInEveryFormat(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(DOCUMENT);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(EnumSet.allOf(OutputFormat.class));
        assertShown(Files.readString(root.resolve("document.html")).replaceAll("<[^>]*>", ""));
        assertShown(
            WordRun.text(DocxArchive.read(root.resolve("document.docx")).text("word/document.xml"))
        );
        try (PDDocument document = Loader.loadPDF(root.resolve("document.pdf").toFile())) {
            assertShown(new PDFTextStripper().getText(document));
        }
    }

    private static void assertShown(String text) {
        String read = text.replace("&lt;", "<").replace("&gt;", ">").replaceAll("\\s+", " ");
        assertTrue(read.contains(PROSE), read);
        assertTrue(read.contains(CODE), read);
    }
}
