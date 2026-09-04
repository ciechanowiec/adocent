package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/**
 * The pages of one archived page-described document, rendered as pictures and recognized.
 *
 * <p>A document that carries no text layer holds its wording in pictures of its pages, and a
 * picture is recognized rather than read. Every page is therefore rendered as a picture at three
 * hundred dots per inch, which is the resolution a scanned page is kept at, and the pictures are
 * handed back one under the other in the order of the pages, so that a wording running over a page
 * break is still one wording. The pages are read side by side, because the models read one page at
 * a time on one thread and a scanned document has as many pages as it has, while a page is read as
 * the same text whichever thread read it.
 *
 * <p>The pictures are rendered into a directory of their own that is taken away once the call has
 * ended, however the call turned out.
 *
 * @param file the archived document
 */
record RasterizedPages(Path file) {

    private static final String RENDERER = "pdftoppm";

    private static final String RESOLUTION = "-r";

    private static final String DOTS_PER_INCH = "300";

    private static final String PORTABLE_NETWORK_GRAPHICS = "-png";

    private static final String PREFIX = "adocent-recognition";

    private static final String PAGE = "page";

    private static final String SUFFIX = ".png";

    private static final String LINE_BREAK = "\n";

    /**
     * Recognizes the text of the rendered pages.
     *
     * @return the recognized text, or nothing when the pages could not be rendered or none was
     *         recognized
     */
    Optional<String> recognized() {
        try {
            Path directory = Files.createTempDirectory(PREFIX);
            return this.recognizedIn(directory);
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private Optional<String> recognizedIn(Path directory) throws IOException {
        try {
            if (this.rendered(directory).isEmpty()) {
                return Optional.empty();
            }
            List<String> read = pages(directory).parallelStream()
                .map(RasterizedPages::pageText)
                .flatMap(Optional::stream)
                .toList();
            return read.isEmpty() ? Optional.empty() : Optional.of(String.join(LINE_BREAK, read));
        } finally {
            discarded(directory);
        }
    }

    /*
     * A page the runtime fails to decode is a page no text was read in, like a picture the runtime
     * fails to decode, and the pages that were read still stand.
     */
    private static Optional<String> pageText(Path page) {
        try {
            return Optional.ofNullable(ImageIO.read(page.toFile())).flatMap(picture -> new Recognition(picture).said());
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private Optional<String> rendered(Path directory) {
        return new ToolRun(
            List.of(
                RENDERER,
                RESOLUTION,
                DOTS_PER_INCH,
                PORTABLE_NETWORK_GRAPHICS,
                this.file().toString(),
                directory.resolve(PAGE).toString()
            )
        ).said();
    }

    /*
     * The renderer numbers the pages with as many digits as the last page takes, so the names sort
     * into the order the pages are read in.
     */
    private static List<Path> pages(Path directory) throws IOException {
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.filter(page -> page.toString().endsWith(SUFFIX)).sorted().toList();
        }
    }

    /*
     * Takes the pictures away once the call has ended, the deepest entries first. A picture that
     * cannot be taken away lies outside the project of the author and is nothing they read, so
     * nothing is raised over it.
     */
    private static void discarded(Path directory) {
        try (Stream<Path> entries = Files.walk(directory)) {
            entries.sorted(Comparator.reverseOrder()).forEach(RasterizedPages::deleted);
        } catch (IOException _) {
            // The pictures are rendered outside the project of the author and are nothing they read.
        }
    }

    private static void deleted(Path entry) {
        try {
            Files.deleteIfExists(entry);
        } catch (IOException _) {
            // An entry left behind lies outside the project of the author and is nothing they read.
        }
    }
}
