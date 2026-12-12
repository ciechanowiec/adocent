package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.pdf.PdfConversion;
import eu.ciechanowiec.adocent.convert.pdf.PdfPasses;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unsuccessful layout passes cannot replace the last complete PDF.
 */
class PdfPassesTest {

    @Test
    @SneakyThrows
    void boundsPassesWhenTheRendererNeverReportsStability(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written("= No measurement\n\nBody.\n");
        PdfConversion end = new PdfConversion(
            new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input))),
            workspace.resources("convert:\n  footnotes: end")
        );
        OutputFile output = new OutputFile(workspace.repository(), input, OutputFormat.PDF);
        String earlier = "Earlier complete PDF";
        Files.writeString(output.path(), earlier);
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> output.replacedBy(target -> PdfPasses.rendered(_ -> end.into(target)))
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("32 passes"));
        assertEquals(earlier, Files.readString(output.path()));
        assertFalse(Files.exists(root.resolve("document.pdf.part")));
    }

    @Test
    void explainsUnreadableMeasurements(@TempDir Path root) {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> PdfPasses.rendered(
                path -> moved(path, root.resolve("measurement.json"))
            )
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("measurements could not be read"));
        assertTrue(Files.exists(root.resolve("measurement.json")));
    }

    @SneakyThrows
    private static void moved(Path source, Path target) {
        Files.move(source, target);
    }
}
