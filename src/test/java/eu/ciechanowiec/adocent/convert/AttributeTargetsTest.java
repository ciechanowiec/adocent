package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Every file a converter reads or writes because an attribute of the document names it stays inside
 * the project repository, and a target no converter reads is left alone.
 *
 * <p>Each case is the header of a document, with {@code OUTSIDE} standing for a directory outside the
 * repository that holds a stylesheet, a docinfo file, an image and a PDF. The check runs before any
 * converter does, so a refused target is refused before anything is read.
 */
class AttributeTargetsTest {

    private static final String OUTSIDE = "OUTSIDE";

    private static final String BODY = "\n\n== Body\n\nText.\n";

    @ParameterizedTest
    @ValueSource(
        strings = {
            ":stylesheet: OUTSIDE/style.css",
            ":stylesdir: OUTSIDE\n:stylesheet: style.css",
            ":linkcss:\n:copycss: OUTSIDE/style.css\n:stylesheet: style.css",
            ":linkcss:\n:copycss:\n:stylesdir: OUTSIDE\n:stylesheet: style.css",
            ":linkcss:\n:copycss:\n:stylesheet: OUTSIDE/style.css",
            ":docinfo: shared\n:docinfodir: OUTSIDE",
            ":docinfo1:\n:docinfodir: OUTSIDE",
            ":icons:\n:iconsdir: OUTSIDE",
            ":icons:\n\nThe heart icon:OUTSIDE/heart[] beats.",
            ":icons: font\n\n[NOTE,icon=OUTSIDE/note.png]\nA note.",
            ":front-cover-image: OUTSIDE/cover.pdf",
            ":back-cover-image: OUTSIDE/cover.png",
            ":title-page-background-image: OUTSIDE/cover.png",
            ":page-foreground-image: OUTSIDE/cover.png",
            ":front-cover-image: a:/../../../../../../../../OUTSIDE/cover.png",
            ":stylesheet: //OUTSIDE/style.css",
            ":imagesdir: images\n:title-logo-image: ../OUTSIDE-RELATIVE/cover.png"
        }
    )
    void refusesATargetAConverterReadsOutsideTheRepository(String header, @TempDir Path root, @TempDir Path outside) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> checked(root, outside, header)
        );
        assertTrue(String.valueOf(refusal.getMessage()).contains("Project path safety rejected"), refusal.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ":linkcss:\n:stylesdir: https://example.org/styles\n:stylesheet: site.css",
            ":linkcss:\n:stylesdir: OUTSIDE\n:stylesheet: style.css",
            ":stylesheet: https://example.org/site.css",
            ":stylesheet: styles/site.css",
            ":linkcss:\n:copycss:\n:stylesdir: styles\n:stylesheet: site.css",
            ":docinfo: shared",
            ":icons: font\n:iconsdir: OUTSIDE\n\nThe heart icon:heart[] beats.",
            ":icons:\n:iconsdir: images/icons\n\nThe heart icon:heart[] beats.",
            ":icons:\n\n[NOTE,icon=https://example.org/note.png]\nA note.",
            ":icons:\n\n----\nicon:OUTSIDE/heart[]\n----",
            ":front-cover-image: cover.pdf\n:back-cover-image: ~\n:title-logo-image: none",
            ":page-background-image: image:background.png[]"
        }
    )
    void leavesATargetInsideTheRepositoryOrOneNoConverterReads(
        String header, @TempDir Path root, @TempDir Path outside
    ) {
        assertDoesNotThrow(() -> checked(root, outside, header));
    }

    /*
     * A docinfo file inside the repository that is a link to a file outside it is read through the
     * link, so the link is refused as a linked image is.
     */
    @Test
    @SneakyThrows
    void refusesADocinfoFileThatLinksOutsideTheRepository(@TempDir Path root, @TempDir Path outside) {
        Path secret = Files.writeString(outside.resolve("secret.html"), "<meta name=\"secret\">");
        ConvertWorkspace.at(root);
        Files.createSymbolicLink(root.resolve("docinfo.html"), secret);
        assertThrows(FailedRunException.class, () -> checked(root, outside, ":docinfo: shared"));
    }

    @SneakyThrows
    private static void checked(Path root, Path outside, String header) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Files.writeString(outside.resolve("style.css"), "body { color: red; }");
        String document = "= Probe\n" + header.replace("OUTSIDE-RELATIVE", root.relativize(outside).toString())
            .replace(OUTSIDE, outside.toString()) + BODY;
        SafePath input = workspace.written(document);
        new LocalReferences(workspace.repository(), input, workspace.parsed(input).document()).verified();
    }
}
