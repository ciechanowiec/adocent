package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a conversion does about the files a document points at.
 *
 * <p>A conversion reads a document with every safeguard of the parser turned off, because the
 * previous implementation did and the renderings people have depend on it. That makes every file a
 * document names something the conversion is answerable for, so each one is held to project path
 * safety and none of them is fetched over the network. Both refusals stop the run before any format
 * is written.
 *
 * <p>What a document only shows rather than points at is not a reference: an image macro written
 * inside a code span or a listing block is text about a picture, not a picture, and a conversion
 * leaves it alone.
 */
class ReferencedFilesTest {

    private static final String REMOTE_PICTURE = "https://example.com/picture.png";

    private static final String PICTURE = "picture.png";

    @Test
    void refusesADocumentIncludingARemoteFile(@TempDir Path root) {
        assertEquals(
            "The included file https://example.com/part.adoc names a remote URL, "
                + "which a conversion does not fetch",
            refused(
                root,
                """
                    = Title

                    include::https://example.com/part.adoc[]
                    """
            )
        );
    }

    @Test
    void refusesADocumentShowingARemotePicture(@TempDir Path root) {
        assertEquals(
            "The image %s names a remote URL, which a conversion does not fetch".formatted(REMOTE_PICTURE),
            refused(root, "= Title%n%nimage::%s[A picture]%n".formatted(REMOTE_PICTURE))
        );
    }

    @Test
    void refusesADocumentShowingAPictureOverWhicheverProtocolThePageIsRead(@TempDir Path root) {
        assertEquals(
            "The image //example.com/picture.png names a remote URL, which a conversion does not fetch",
            refused(root, "= Title\n\nimage:://example.com/picture.png[A picture]\n")
        );
    }

    @Test
    void refusesADocumentIncludingAFileOutsideTheProject(@TempDir Path root) {
        assertEquals(
            ("Project path safety rejected %s, which leaves the project repository "
                + "or passes through a symbolic link").formatted(root.resolve("../outside.adoc")),
            refused(root, "= Title\n\ninclude::../outside.adoc[]\n")
        );
    }

    @Test
    void convertsADocumentWritingAnImageMacroInsideACodeSpan(@TempDir Path root) {
        assertEquals(
            List.of("document.html"),
            converted(root, "= Title%n%nWrite `image::%s[]` to show it.%n".formatted(REMOTE_PICTURE))
        );
    }

    @Test
    void convertsADocumentWritingAnImageMacroInsideAListingBlock(@TempDir Path root) {
        assertEquals(
            List.of("document.html"),
            converted(
                root,
                """
                    = Title

                    ----
                    image::%s[]
                    ----
                    """.formatted(REMOTE_PICTURE)
            )
        );
    }

    @Test
    void convertsADocumentShowingAPictureFoundThroughTheImageDirectory(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        ConvertWorkspace.copied(PICTURE, pictures(root).resolve(PICTURE));
        assertEquals(
            List.of("document.html"),
            produced(
                root,
                workspace.written(
                    """
                        = Title
                        :imagesdir: assets

                        image::picture.png[A picture]
                        """
                )
            )
        );
    }

    private static String refused(Path root, CharSequence text) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath document = workspace.written(text);
        return String.valueOf(
            assertThrows(FailedRunException.class, () -> produced(root, document)).getMessage()
        );
    }

    private static List<String> converted(Path root, CharSequence text) {
        return produced(root, ConvertWorkspace.at(root).written(text));
    }

    /*
     * The names of the output files the run left behind, which is empty when it stopped before any.
     */
    private static List<String> produced(Path root, SafePath document) {
        new ConversionRun(ProjectRuleSet.of(root), document).produced(EnumSet.of(OutputFormat.HTML));
        return Stream.of(OutputFormat.values())
            .map(format -> "document.%s".formatted(format.label()))
            .filter(name -> Files.isRegularFile(root.resolve(name)))
            .toList();
    }

    private static Path pictures(Path root) {
        Path directory = root.resolve("assets");
        try {
            return Files.createDirectories(directory);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
