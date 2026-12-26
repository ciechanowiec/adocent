package eu.ciechanowiec.adocent.convert.pdf;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * What a fixture document paints once it is rendered to PDF, read back independently of the converter.
 *
 * <p>Each page holds the runs of glyphs the PDF shows, with their extent and baseline, and the paths it
 * strokes, with their extent, width and colour.
 *
 * @param pages the pages of the rendered fixture, in order
 */
public record PaintedPages(JsonNode pages) {

    public static final double TOLERANCE = 0.1;

    /**
     * Renders a fixture kept beside the tests to PDF and reads what it paints.
     *
     * @param root    the directory the fixture is converted in
     * @param fixture the name of the fixture, without its {@code .adoc} suffix
     * @return the pages of the rendered fixture
     */
    @SneakyThrows
    public static PaintedPages rendered(Path root, String fixture) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.carried(fixture + ".adoc");
        new PdfConversion(
            new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input))),
            workspace.resources()
        ).into(root.resolve(fixture + ".pdf"));
        StyledEngine.engine().requiring(workspace.carried("paint-evidence.rb").value().toString());
        return new PaintedPages(
            new ObjectMapper().readTree(Files.readString(root.resolve(fixture + "-evidence.json")))
        );
    }

    /**
     * Gives the first page that shows a run of exactly the given glyphs.
     *
     * @param token the glyphs of the run
     * @return the page
     */
    public JsonNode page(String token) {
        return this.pages().valueStream().filter(
            value -> value.get("text").valueStream().anyMatch(run -> token.equals(run.get("text").asString()))
        ).findFirst().orElseThrow();
    }

    /**
     * Gives the first run of exactly the given glyphs on a page.
     *
     * @param page  the page
     * @param token the glyphs of the run
     * @return the run
     */
    public static JsonNode text(JsonNode page, String token) {
        return page.get("text").valueStream().filter(run -> token.equals(run.get("text").asString()))
            .findFirst().orElseThrow();
    }

    /**
     * Whether a stroked path surrounds a run: it reaches past both ends of the run and crosses its
     * baseline.
     *
     * @param stroke the stroked path
     * @param text   the run
     * @return whether the path surrounds the run
     */
    public static boolean enclosing(JsonNode stroke, JsonNode text) {
        return stroke.get("left").asDouble() <= text.get("left").asDouble() + TOLERANCE
            && stroke.get("right").asDouble() >= text.get("right").asDouble() - TOLERANCE
            && stroke.get("bottom").asDouble() < text.get("baseline").asDouble()
            && stroke.get("top").asDouble() > text.get("baseline").asDouble();
    }
}
