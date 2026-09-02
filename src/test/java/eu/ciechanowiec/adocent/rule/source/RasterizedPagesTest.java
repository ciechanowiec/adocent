package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What recognition reads in the rendered pages of a scanned document, and in a file that is no
 * document at all.
 *
 * <p>The scanned document is the one carried in the test resources, because no generator writes a
 * page that is a picture of print. A file the renderer cannot open renders no page, so nothing is
 * recognized.
 */
class RasterizedPagesTest {

    private static final Path STATUTE
        = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.pdf");

    private static final String LINE = "w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej.";

    private static final String DOCUMENT = "not-a-document.pdf";

    private static final String PROSE = "not a document";

    @Test
    void recognizesTheWordingOfAScannedDocument() {
        assertTrue(new RasterizedPages(STATUTE).recognized().orElseThrow().contains(LINE));
    }

    @Test
    @SneakyThrows
    void readsNothingOutOfAFileThatIsNoDocument(@TempDir Path workspace) {
        Path file = workspace.resolve(DOCUMENT);
        Files.writeString(file, PROSE);
        assertTrue(new RasterizedPages(file).recognized().isEmpty());
    }
}
