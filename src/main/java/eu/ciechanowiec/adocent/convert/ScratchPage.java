package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * A page rendered into a scratch file of its own and read back as text.
 *
 * <p>The converter writes a page to a file rather than handing it back, and a preview may write
 * nothing into the project repository, so the page goes to a file in the temporary directory of the
 * running process. The file is taken away however the rendering turns out, so a preview kept current
 * for hours leaves nothing behind for each time it was rendered.
 */
@UtilityClass
final class ScratchPage {

    private static final String PREFIX = "adocent-preview-";

    private static final String SUFFIX = ".html";

    /**
     * Renders one page and reads it back.
     *
     * @param rendering the rendering that writes the page
     * @return the page the rendering wrote
     */
    @SneakyThrows
    static String written(Rendering rendering) {
        Path scratch = Files.createTempFile(PREFIX, SUFFIX);
        try {
            rendering.into(scratch);
            return Files.readString(scratch);
        } finally {
            discarded(scratch);
        }
    }

    /*
     * A scratch file that cannot be taken away is left where it lies, because what the rendering
     * produced or what stopped it is what the caller is waiting for.
     */
    private static void discarded(Path scratch) {
        try {
            Files.deleteIfExists(scratch);
        } catch (IOException _) {
            // The rendering is what the run is about, and a leftover scratch file changes nothing in it.
        }
    }
}
