package eu.ciechanowiec.adocent.convert.pdf;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import lombok.SneakyThrows;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * One rendering of the drawn pictures as the PDF backend wrote it and as the recompression wrote it again, read back.
 *
 * <p>Both files hold the same rendering rather than two renderings of the same document, so every
 * difference between them is one the recompression made.
 *
 * @param root the isolated conversion directory
 */
public record CompactionEvidence(Path root) {

    /**
     * The name of the file the PDF backend wrote.
     */
    public static final String RAW = "raw.pdf";

    /**
     * The name of the file the recompression wrote from it.
     */
    public static final String COMPACTED = "compacted.pdf";

    /**
     * A document showing the drawn pictures, with a footnote, an internal link, an external link and
     * two sections, so that every structure a reader follows is there to be kept.
     */
    public static final String DOCUMENT = """
        = Compacted Pictures

        == Diagram

        The boxes stand above <<bands>>.footnote:[The boxes are drawn for this test.] \
        The https://example.org[example site] is linked.

        .Boxes
        image::diagram.png[Boxes joined by lines,width=60%]

        .Overlay
        image::overlay.png[A translucent circle,width=40%]

        [[bands]]
        == Bands

        .Bands
        image::bands.jpg[Bands of color,width=50%]
        """;

    /**
     * The name of the list of pages in what is read back from either file.
     */
    static final String PAGES = "pages";

    /**
     * Renders the document once, has the recompression write it again, and reads both back.
     *
     * @param placement where the footnotes of the rendering are placed
     * @return what a reader sees in each file, by the name of the file
     */
    @SneakyThrows
    public JsonNode compared(FootnotePlacement placement) {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        new DrawnPictures(this.root()).written();
        SafePath input = workspace.written(DOCUMENT);
        new PdfConversion(
            new SourceDocument(input),
            new CitationTree(
                new CitationReading(workspace.parsed(input)), false, placement == FootnotePlacement.FLOATING
            ),
            workspace.resources("convert:\n  footnotes: " + placement.value())
        ).into(this.root().resolve(RAW));
        new CompactedPdf(copying(this.root().resolve(RAW))).into(this.root().resolve(COMPACTED));
        StyledEngine.engine().requiring(workspace.carried("image-evidence.rb").value().toString());
        return new ObjectMapper().readTree(Files.readString(this.root().resolve("image-evidence.json")));
    }

    /**
     * Gives a rendering that writes a copy of an existing file.
     *
     * @param rendered the file to copy
     * @return the rendering
     */
    public static Rendering copying(Path rendered) {
        return target -> copied(rendered, target);
    }

    /**
     * Gives every picture of one file, page after page.
     *
     * @param pdf what was read back from the file
     * @return the pictures
     */
    static List<JsonNode> pictures(JsonNode pdf) {
        return pdf.get(PAGES).valueStream().flatMap(page -> page.get("pictures").valueStream()).toList();
    }

    /**
     * Describes what a reader decodes from a picture: its dimensions, its color model, its samples and
     * those of its mask, without the stored bytes that the compression decides.
     *
     * @param picture one picture read back from a file
     * @return the description
     */
    static String seen(JsonNode picture) {
        JsonNode mask = picture.path("mask");
        return String.join(
            "|",
            picture.get("width").toString(), picture.get("height").toString(), picture.get("bits").toString(),
            picture.get("colors").asString(), picture.get("decoded").asString(),
            mask.isObject() ? seen(mask) : ""
        );
    }

    @SneakyThrows
    private static void copied(Path source, Path target) {
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
    }
}
