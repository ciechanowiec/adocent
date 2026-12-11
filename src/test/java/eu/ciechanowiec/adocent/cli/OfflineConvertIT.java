package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSDocument;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An HTML, PDF and DOCX conversion the archive performs reads nothing outside the repository it
 * converts in and looks no name up anywhere but in the hosts file the process names.
 *
 * <p>The archive is started as {@link TracedRun} starts it, the way the launcher does. It carries a
 * runtime image reference, so it could start a container, and the conversion is performed in the
 * process all the same, because neither format needs a tool the image installs. The document shows an
 * SVG picture whose text names families a machine commonly has installed, so a PDF backend that
 * looked for fonts on the machine would read them, and a PNG and a JPEG picture, so the recompression
 * that finishes the PDF has pictures of both kinds to write again. It writes nothing to standard
 * error, and the temporary directory it is given is gone once the run has ended.
 *
 * <p>A DOCX conversion is one a copy carrying a reference hands to the runtime image, so it is traced
 * from a copy of the archive carrying none, which is the copy the image runs. The DOCX writer runs in
 * that process, reads the pictures from the repository and highlights code with the Rouge the archive
 * carries, so the copy, its temporary directory and the repository are all a DOCX conversion reads.
 *
 * <p>Flight Recorder sees the files Java reads and not the ones the Ruby runtime reads through its
 * native calls, which is how the PDF backend opens a font file. That the PDF reads no installed font
 * is therefore read from the PDF itself: every font it names is one a font file of the archive
 * carries, or one of the standard fonts a PDF names without embedding.
 */
class OfflineConvertIT {

    private static final String DOCUMENT = "offline.adoc";

    private static final int WIDTH = 96;

    private static final int HEIGHT = 48;

    /*
     * The SVG, the PNG and the JPEG picture the document shows.
     */
    private static final long PICTURES = 3;

    /*
     * The tag a PDF writer puts before the name of a font it embeds only a subset of.
     */
    private static final Pattern SUBSET = Pattern.compile("^[0-9A-Za-z]{6}\\+");

    @Test
    @SneakyThrows
    void convertsToHtmlAndPdfWithoutReadingOutsideTheRepositoryOrLookingAnythingUp(@TempDir Path workspace) {
        Path project = workspace.resolve("project");
        Outcome initialized = TracedRun.initialized(created(project));
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        written(project);
        Traced converted = new TracedRun(workspace).traced(
            project, "convert", DOCUMENT, "--to", "html", "--to", "pdf"
        );
        Outcome outcome = converted.outcome();
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals("", outcome.diagnostics());
        assertTrue(outcome.output().contains("offline.html"), outcome.output());
        assertTrue(outcome.output().contains("offline.pdf"), outcome.output());
        assertTrue(Files.readString(project.resolve("offline.html")).contains("labelled.svg"));
        assertEquals("%PDF-1.5", header(project.resolve("offline.pdf")));
        String text = text(project.resolve("offline.pdf"));
        assertTrue(text.contains("Gateway"), text);
        Set<String> carried = carried();
        List<String> foreign = fonts(project.resolve("offline.pdf")).stream()
            .filter(font -> !carried.contains(font))
            .toList();
        assertEquals(List.of(), foreign);
        assertEquals(List.of(), converted.readInHome());
        assertEquals(List.of(), converted.readOutside());
        assertTrue(converted.readItsHostsFile());
        assertEquals(List.of(), converted.left());
    }

    @Test
    @SneakyThrows
    void convertsToDocxWithoutReadingOutsideTheRepositoryOrLookingAnythingUp(@TempDir Path workspace) {
        Path project = workspace.resolve("project");
        Outcome initialized = TracedRun.initialized(created(project));
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        written(project);
        Traced converted = TracedRun.inImage(workspace).traced(project, "convert", DOCUMENT, "--to", "docx");
        Outcome outcome = converted.outcome();
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals("", outcome.diagnostics());
        assertTrue(outcome.output().contains("offline.docx"), outcome.output());
        try (ZipFile archive = new ZipFile(project.resolve("offline.docx").toFile())) {
            assertTrue(part(archive, "word/document.xml").contains("The box below is labelled."));
            assertTrue(part(archive, "word/footnotes.xml").contains("The label is drawn for this test."));
            assertEquals(PICTURES, archive.stream().filter(entry -> entry.getName().startsWith("word/media/")).count());
        }
        assertEquals(List.of(), converted.readInHome());
        assertEquals(List.of(), converted.readOutside());
        assertTrue(converted.readItsHostsFile());
        assertEquals(List.of(), converted.left());
    }

    /*
     * A document that names a stylesheet outside the repository and asks for it to be read into the
     * page is refused before anything is read, and no page is written.
     */
    @Test
    @SneakyThrows
    void refusesAStylesheetOutsideTheRepositoryRatherThanReadingItIntoThePage(@TempDir Path workspace) {
        Path project = workspace.resolve("project");
        Outcome initialized = TracedRun.initialized(created(project));
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        Path secret = Files.writeString(workspace.resolve("secret.css"), "body::after { content: \"SECRET\"; }");
        String starter = Files.readString(project.resolve("README.adoc"));
        String header = starter.substring(0, starter.indexOf("== Introduction"))
            .replace(":linkcss:\n", ":linkcss!:\n")
            .replaceFirst("(?m)^:stylesdir: .*$", ":stylesdir: .")
            .replaceFirst("(?m)^:stylesheet: .*$", ":stylesheet: " + secret);
        Files.writeString(project.resolve(DOCUMENT), header + "== Styled\n\nThe page is styled.\n");
        Traced converted = new TracedRun(workspace).traced(project, "convert", DOCUMENT, "--to", "html");
        Outcome outcome = converted.outcome();
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.output());
        assertTrue(outcome.diagnostics().contains("Project path safety rejected"), outcome.diagnostics());
        assertFalse(Files.exists(project.resolve("offline.html")));
        assertEquals(List.of(), converted.read().stream().filter(secret::equals).toList());
    }

    @SneakyThrows
    private static String part(ZipFile archive, String name) {
        try (InputStream input = archive.getInputStream(archive.getEntry(name))) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @SneakyThrows
    private static Path created(Path directory) {
        return Files.createDirectories(directory);
    }

    @SneakyThrows
    private static void written(Path project) {
        Files.writeString(
            project.resolve("labelled.svg"),
            """
                <svg xmlns="http://www.w3.org/2000/svg" width="200" height="60" viewBox="0 0 200 60">
                  <rect x="1" y="1" width="198" height="58" fill="none" stroke="black"/>
                  <text x="20" y="38" font-family="Arial, Helvetica Neue, DejaVu Sans, Liberation Sans"
                        font-size="20">Gateway</text>
                </svg>
                """
        );
        ImageIO.write(banded(), "png", project.resolve("bands.png").toFile());
        ImageIO.write(banded(), "jpg", project.resolve("bands.jpg").toFile());
        String starter = Files.readString(project.resolve("README.adoc"));
        String header = starter.substring(0, starter.indexOf("== Introduction"));
        String body = """
            == Pictures

            The box below is labelled.footnote:[The label is drawn for this test.]

            image::labelled.svg[A labelled box,width=40%]

            image::bands.png[Bands in a lossless picture,width=30%]

            image::bands.jpg[Bands in a photographic picture,width=30%]
            """;
        Files.writeString(project.resolve(DOCUMENT), header + body);
    }

    /*
     * A picture of three bands of color, drawn without any text, so drawing it reads no font.
     */
    private static BufferedImage banded() {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        List<Color> colors = List.of(Color.RED, Color.GREEN, Color.BLUE);
        int band = WIDTH / colors.size();
        for (int index = 0; index < colors.size(); index++) {
            graphics.setColor(colors.get(index));
            graphics.fillRect(index * band, 0, band, HEIGHT);
        }
        graphics.dispose();
        return image;
    }

    /*
     * The PostScript names of the TrueType fonts the archive carries, and the names of the standard
     * fonts a PDF names without embedding, which are every name a PDF set in no installed font can
     * name. The standard fonts are named as the PDF format names them, without the aliases a reader
     * accepts for them, because one of those aliases is the name of a font installed on many machines.
     */
    @SneakyThrows
    private static Set<String> carried() {
        try (ZipFile archive = new ZipFile(TracedRun.ARCHIVE.toFile())) {
            return Stream.concat(
                archive.stream()
                    .filter(entry -> entry.getName().endsWith(".ttf"))
                    .map(entry -> named(archive, entry)),
                Arrays.stream(Standard14Fonts.FontName.values()).map(Standard14Fonts.FontName::getName)
            ).collect(Collectors.toSet());
        }
    }

    @SneakyThrows
    private static String named(ZipFile archive, ZipEntry entry) {
        try (InputStream input = archive.getInputStream(entry)) {
            return new TTFParser().parse(new RandomAccessReadBuffer(input)).getName();
        }
    }

    /*
     * The names of the fonts the PDF names, without the tag that marks a subset.
     */
    @SneakyThrows
    private static List<String> fonts(Path pdf) {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return fonts(document.getDocument());
        }
    }

    private static List<String> fonts(COSDocument structure) {
        return List.copyOf(structure.getXrefTable().keySet()).stream()
            .map(key -> structure.getObjectFromPool(key).getObject())
            .filter(COSDictionary.class::isInstance)
            .map(COSDictionary.class::cast)
            .filter(dictionary -> COSName.FONT.equals(dictionary.getCOSName(COSName.TYPE)))
            .map(OfflineConvertIT::unprefixed)
            .toList();
    }

    private static String unprefixed(COSDictionary font) {
        return SUBSET.matcher(font.getNameAsString(COSName.BASE_FONT, "")).replaceFirst("");
    }

    @SneakyThrows
    private static String text(Path pdf) {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    @SneakyThrows
    private static String header(Path pdf) {
        byte[] bytes = Files.readAllBytes(pdf);
        return new String(bytes, 0, "%PDF-1.5".length(), StandardCharsets.ISO_8859_1);
    }
}
