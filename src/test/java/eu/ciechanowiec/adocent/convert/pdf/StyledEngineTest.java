package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The engine the PDF styling is loaded into.
 *
 * <p>The styling is Ruby. The bundled PDF reader inspects the source-record columns and text sizes
 * in an actual PDF. Another behavior is visible in every backend: it restyles each ordered list by how
 * deeply that list is nested, walking a fixed sequence of styles as it descends. A document carrying
 * nested ordered lists therefore comes back marked differently from an engine the styling reached
 * than from one it did not, and no outside program is needed to see the difference.
 *
 * <p>That is read here twice over, because the engine has two things to answer for. It has to carry
 * the styling, and it has to keep the styling to itself, since loading Ruby of this kind marks the
 * whole runtime it is loaded into and the runtime documents are read with must stay unmarked.
 */
class StyledEngineTest {

    private static final String SIZE = "size";

    private static final double SOURCE_SIZE = 7.5;

    private static final Pattern MARKED_LIST = Pattern.compile("<ol class=\"([^\"]+)\"");

    private static final String NESTED = """
        = Title

        . First
        .. Inner
        ... Deeper
        .... Fourth
        ..... Fifth
        ...... Sixth
        ....... Seventh
        . Second
        """;

    private static final List<String> RESTYLED = List.of(
        "upperalpha", "upperroman", "lowergreek", "lowerroman", "korean-consonant", "hebrew", "cjk-decimal"
    );

    private static final List<String> PLAIN = List.of(
        "arabic", "loweralpha", "lowerroman", "upperalpha", "upperroman", "arabic", "arabic"
    );

    @Test
    void restylesEveryOrderedListByHowDeeplyThatListIsNested() {
        assertEquals(RESTYLED, styles(StyledEngine.engine()));
    }

    @Test
    void keepsThatStylingOutOfTheEngineEveryDocumentIsReadWith() {
        assertEquals(
            List.of(RESTYLED, PLAIN),
            List.of(styles(StyledEngine.engine()), styles(new AsciidoctorEngine()))
        );
    }

    @Test
    void restylesListsInsideATableCell() {
        String table = "= Title\n\n[cols=\"a\"]\n|===\n|\n"
            + NESTED.substring(NESTED.indexOf(". First")) + "|===\n";
        assertEquals(RESTYLED, styles(StyledEngine.engine(), table));
    }

    @Test
    @SneakyThrows
    void drawsSourceFieldsInSmallerPairedColumnsInTheActualPdf(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        new PdfConversion(
            new SourceDocument(workspace.sourceRecord()),
            new CitationTree(new CitationReading(workspace.parsed(workspace.sourceRecord()))), workspace.resources()
        ).into(root.resolve("source-record.pdf"));
        JsonNode evidence = pdfRuns(workspace);
        JsonNode runs = evidence.get("runs");
        double body = run(runs, "The adjacent body describes the gate.").get(SIZE).asDouble();
        assertRow(runs, "Title", "Gate Record Details", body);
        assertRow(runs, "Type", "Other", body);
        assertRow(runs, "Description", "Paper index of records", body);
        assertRow(runs, "Status", "unknown", body);
        String archive = ".adocent/resources/sources/record.txt";
        String digest = "d60bbe80dfe546f858196df9fd6c6afad3871be37139d61c1c1e67cf2b9c7e87";
        assertRow(runs, "Archived as", archive, body);
        assertRow(runs, "SHA-256", digest, body);
        assertMonospaced(evidence.get("fonts"), archive);
        assertMonospaced(evidence.get("fonts"), digest);
        double sourceSize = run(runs, "Title").get(SIZE).asDouble();
        assertTrue(run(runs, "Plain definition").get(SIZE).asDouble() > sourceSize, runs.toString());
        assertTrue(run(runs, "Displayed:: `example.txt`").get(SIZE).asDouble() > sourceSize, runs.toString());
    }

    private static void assertRow(JsonNode runs, String key, String value, double bodySize) {
        JsonNode term = run(runs, key);
        JsonNode description = run(runs, value);
        assertEquals(SOURCE_SIZE, term.get(SIZE).asDouble());
        assertTrue(description.get(SIZE).asDouble() < bodySize, description.toString());
        assertTrue(term.get("right").asDouble() < description.get("x").asDouble(), runs.toString());
        double offset = Math.abs(term.get("y").asDouble() - description.get("y").asDouble());
        double height = Math.min(term.get(SIZE).asDouble(), description.get(SIZE).asDouble());
        assertTrue(offset < height, runs.toString());
        assertEquals(run(runs, "Gate Record Details").get("x"), description.get("x"));
    }

    private static void assertMonospaced(JsonNode fonts, String literal) {
        JsonNode actual = run(fonts, literal);
        assertTrue(actual.get("font").asString().endsWith("+SourceCodePro-Regular"), actual.toString());
        assertEquals(1, actual.get("widths").size(), actual.toString());
    }

    @SneakyThrows
    private static JsonNode pdfRuns(ConvertWorkspace workspace) {
        StyledEngine.engine().requiring(workspace.carried("source-record-runs.rb").value().toString());
        return new ObjectMapper().readTree(Files.readString(workspace.root().resolve("source-record-runs.json")));
    }

    private static JsonNode run(JsonNode runs, String text) {
        return runs.valueStream().filter(run -> text.equals(run.get("text").asString())).findFirst().orElseThrow();
    }

    /*
     * The style every ordered list of the nested document is marked with, outermost list first.
     * A rendering carrying no ordered list at all is answered with the rendering itself, so a run
     * that reads nothing reports what it read instead of quietly agreeing with an empty expectation.
     */
    private static List<String> styles(AsciidoctorEngine engine) {
        return styles(engine, NESTED);
    }

    private static List<String> styles(AsciidoctorEngine engine, String source) {
        String rendered = engine.converted(
            source, Options.builder().safe(SafeMode.UNSAFE).standalone(false).build()
        );
        Matcher marked = MARKED_LIST.matcher(rendered);
        List<String> found = new ArrayList<>();
        while (marked.find()) {
            found.add(Optional.ofNullable(marked.group(1)).orElse(""));
        }
        return found.isEmpty() ? List.of(rendered) : List.copyOf(found);
    }
}
