package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A PDF export that cannot draw a picture stops and names it, and one that draws them all goes on.
 */
class UndrawnPicturesTest {

    private static final String DRAWING
        = "<svg xmlns='http://www.w3.org/2000/svg' width='9' height='9'><rect width='9' height='9'";

    private static final String KEPT = "the previous export";

    private static final String UNREADABLE = "because it is damaged or in a format other than PNG, JPEG, or SVG";

    private static final String MISSING = "because the file is missing or cannot be read";

    @ParameterizedTest
    @CsvSource(
        {
            "damaged.png", "short.png", "text.png", "moving.gif", "broken.svg", "missing.png"
        }
    )
    void stopsAtAPictureItCannotDrawAsABlockAndInline(String picture, @TempDir Path root) {
        String reason = "missing.png".equals(picture) ? MISSING : UNREADABLE;
        String refusal = "The PDF export cannot draw the image pictures/%s, %s".formatted(picture, reason);
        assertEquals(refusal, refused(root, "image::pictures/%s[Gate]".formatted(picture)));
        assertEquals(refusal, refused(root, "The gate image:pictures/%s[Gate] opens.".formatted(picture)));
    }

    /*
     * The places a picture stands in beside the body of the document, and a picture found through the
     * images directory.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            ":imagesdir: pictures\n\n== Body\n\nimage::damaged.png[Gate]",
            ":imagesdir: pictures\n\n== Body\n\nThe gate image:damaged.png[Gate] opens.",
            "\n== Body\n\n|===\n|Gate image:pictures/damaged.png[Gate]\n|===",
            "\n== Body\n\n|===\na|image::pictures/damaged.png[Gate]\n|===",
            "\n== Body\n\nThe gate.footnote:[Drawn as image:pictures/damaged.png[Gate] here.]",
            ":front-cover-image: image:pictures/damaged.png[]\n\n== Body\n\nText.",
            ":back-cover-image: image:pictures/damaged.png[]\n\n== Body\n\nText.",
            ":page-background-image: image:pictures/damaged.png[]\n\n== Body\n\nText.",
            ":title-page:\n:title-logo-image: image:pictures/damaged.png[]\n\n== Body\n\nText."
        }
    )
    void namesAPictureWhereverItStands(String document, @TempDir Path root) {
        assertEquals(
            "The PDF export cannot draw the image pictures/damaged.png, " + UNREADABLE, refusedWhole(root, document)
        );
    }

    /*
     * A page that opens with a cover is measured like every other page once the cover is drawn.
     */
    @Test
    void drawsACoverOfADocumentWithFootnotes(@TempDir Path root) {
        assertTrue(
            Files.exists(
                converted(
                    ConvertWorkspace.at(root),
                    ":front-cover-image: image:pictures/whole.png[]\n\n== Body\n\nText.footnote:[Kept.]"
                )
            )
        );
    }

    @Test
    void namesABackgroundThatIsMissing(@TempDir Path root) {
        assertEquals(
            "The PDF export cannot draw the image pictures/missing.png, " + MISSING,
            refusedWhole(root, ":page-background-image: image:pictures/missing.png[]\n\n== Body\n\nText.")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"image::%s[Gate]", "The gate image:%s[Gate] opens."})
    void saysThatAPictureWrittenIntoTheDocumentCannotBeDrawn(String macro, @TempDir Path root) {
        String data = "data:image/png;base64," + Base64.getEncoder().encodeToString(new byte[] {1, 2, 3});
        assertEquals(
            "The PDF export cannot draw an image written into the document, " + UNREADABLE,
            refused(root, macro.formatted(data))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"floating", "end"})
    @SneakyThrows
    void leavesThePreviousExportAsItWas(String footnotes, @TempDir Path root) {
        Path export = root.resolve("document.pdf");
        Files.writeString(export, KEPT);
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Files.writeString(
            root.resolve(".adocent/adocent.yaml"), "\nconvert:\n  footnotes: " + footnotes + "\n",
            StandardOpenOption.APPEND
        );
        assertThrows(
            FailedRunException.class,
            () -> converted(workspace, "\n== Body\n\nA note.footnote:[Kept.]\n\nimage::pictures/damaged.png[Gate]")
        );
        assertEquals(KEPT, Files.readString(export));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "image::pictures/whole.png[Gate]\n\nThe image:pictures/whole.png[Gate] and image:pictures/whole.svg[].",
            "image::pictures/whole.svg[Gate]\n\nimage::pictures/whole.jpg[Gate]",
            "A note.footnote:[See image:pictures/whole.png[Gate].]\n\n|===\na|image::pictures/whole.png[Gate]\n|==="
        }
    )
    void drawsEveryPictureItCan(String body, @TempDir Path root) {
        assertTrue(Files.exists(converted(ConvertWorkspace.at(root), "\n== Body\n\n" + body)));
    }

    /*
     * An icon that has no picture is written as its label, which says as much as the picture would.
     */
    @Test
    void writesTheLabelOfAnIconThatHasNoPicture(@TempDir Path root) {
        assertTrue(
            Files.exists(
                converted(ConvertWorkspace.at(root), ":icons:\n\n== Body\n\nNOTE: The gate is closed.")
            )
        );
    }

    private static String refused(Path root, String body) {
        return refusedWhole(root, "\n== Body\n\n" + body);
    }

    private static String refusedWhole(Path root, String document) {
        return String.valueOf(
            assertThrows(FailedRunException.class, () -> converted(ConvertWorkspace.at(root), document)).getMessage()
        );
    }

    @SneakyThrows
    private static Path converted(ConvertWorkspace workspace, String document) {
        Path pictures = Files.createDirectories(workspace.root().resolve("pictures"));
        BufferedImage opaque = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        byte[] whole = written(new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB), "png");
        byte[] damaged = whole.clone();
        Arrays.fill(damaged, 43, damaged.length - 16, (byte) 0);
        Files.write(pictures.resolve("whole.png"), whole);
        Files.write(pictures.resolve("whole.jpg"), written(opaque, "jpg"));
        Files.write(pictures.resolve("moving.gif"), written(opaque, "gif"));
        Files.write(pictures.resolve("damaged.png"), damaged);
        Files.write(pictures.resolve("short.png"), Arrays.copyOf(whole, whole.length / 2));
        Files.writeString(pictures.resolve("text.png"), "no picture");
        Files.writeString(pictures.resolve("whole.svg"), DRAWING + "/></svg>");
        Files.writeString(pictures.resolve("broken.svg"), DRAWING);
        SafePath input = workspace.written("= Gate\n" + document + "\n");
        new ConversionRun(ProjectRuleSet.of(workspace.root()), input).produced(
            Set.of(OutputFormat.PDF), OutputPlacement.beside()
        );
        return workspace.root().resolve("document.pdf");
    }

    @SneakyThrows
    private static byte[] written(BufferedImage picture, String format) {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        ImageIO.write(picture, format, written);
        return written.toByteArray();
    }
}
