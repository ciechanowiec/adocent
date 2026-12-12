package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.StagedResources;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Changing real source, theme or font files between passes must invalidate old measurements.
 */
class FootnoteMeasurementReuseTest {

    private static final int NOTES = 16;

    private static final int REPETITIONS = 10;

    private static final String FONT_CHANGE = "font-file";

    private static final String FIRST_LAYOUT = "{}";

    @ParameterizedTest
    @ValueSource(strings = {"text", "width", "font-size", "line-height", FONT_CHANGE})
    void matchesFreshRenderingAfterMeasurementInputsChange(String change, @TempDir Path root) {
        JsonNode expected = rendered(root.resolve("fresh"), change, false);
        JsonNode actual = rendered(root.resolve("changed"), change, true);
        assertEquals(expected.get("destinations"), actual.get("destinations"));
        assertEquals(expected.get("pages"), actual.get("pages"));
    }

    private static JsonNode rendered(Path root, String change, boolean warm) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        PdfPasses.rendered(manifest -> changedPass(workspace, manifest, change, warm));
        return new FootnoteEvidence(root).read();
    }

    @SneakyThrows
    private static void changedPass(ConvertWorkspace workspace, Path manifest, String change, boolean warm) {
        boolean changed = !warm || !FIRST_LAYOUT.equals(Files.readString(manifest));
        String note = note(changed, change);
        String paragraphs = IntStream.range(0, NOTES)
            .mapToObj(number -> "Claim " + number + ".footnote:[" + note + "]\n\n").collect(Collectors.joining());
        workspace.written("= Measurements\n:notitle:\n\n" + paragraphs);
        String face = changed && FONT_CHANGE.equals(change) ? "SourceSerif4-Bold.ttf" : "SourceSerif4-Regular.ttf";
        Files.copy(
            StagedResources.fonts().resolve(face), workspace.root().resolve("note.ttf"),
            StandardCopyOption.REPLACE_EXISTING
        );
        Path theme = workspace.written("measurement.yml", theme(change, changed)).value();
        nativePass(workspace, manifest, theme);
    }

    private static String note(boolean changed, String change) {
        return changed || !"text".equals(change)
            ? "An explanation of the supporting evidence. ".repeat(REPETITIONS) : "Brief.";
    }

    private static String theme(String change, boolean changed) {
        return """
            extends: basic.yml
            font:
              catalog:
                merge: true
                Measured:
                  normal: note.ttf
            footnotes:
              font-family: Measured
              font-size: %s
            base:
              line-height: %s
            page:
              margin: [36, %s, 48.24, 48.24]
            """.formatted(
            changed && "font-size".equals(change) ? "12" : "8",
            changed && "line-height".equals(change) ? "2" : "1.6",
            changed && "width".equals(change) ? "130" : "48.24"
        );
    }

    private static void nativePass(ConvertWorkspace workspace, Path manifest, Path theme) {
        ConversionResources resources = workspace.resources();
        Attributes attributes = Attributes.builder()
            .attribute("adocent-footnotes", "floating")
            .attribute("adocent-footnote-layout", manifest.toString())
            .attribute("pdf-theme", theme.toString())
            .attribute("pdf-themesdir", resources.themes().toString())
            .attribute("pdf-fontsdir", workspace.root() + "," + StagedResources.fonts() + ",GEM_FONTS_DIR")
            .build();
        Options options = Options.builder().backend("pdf").safe(SafeMode.UNSAFE).standalone(true)
            .baseDir(workspace.root().toFile()).toFile(workspace.root().resolve("notes.pdf").toFile())
            .attributes(attributes).build();
        StyledEngine.engine().rendered(workspace.root().resolve("document.adoc").toFile(), options);
    }
}
