package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The synthetic source exercises real Pandoc output and painted PDF frames in both nesting orders.
 */
class LinkedCodeExportTest {

    private static final List<String> TOKENS = List.of(
        "linked-token", "nested-token", "external-token", "bold-token", "partial-token",
        "front-code", "back-code", "middle-code", "first-code", "second-code", "emphasis-code",
        "nested-code", "remote-code", "cell-code"
    );

    private static final List<String> NORMALS = List.of(
        "front-label", "back-label", "outer-left", "outer-right", "inner-label", "strong-label",
        "slanted-label", "nested-left", "nested-right", "remote-left", "remote-right", "cellbefore", "cellafter"
    );

    private static final List<String> MIXED_LABELS = List.of(
        "front-label front-code", "back-code back-label", "outer-left middle-code outer-right",
        "first-code inner-label second-code", "strong-label emphasis-code slanted-label",
        "nested-left nested-code nested-right", "remote-left remote-code remote-right",
        "cellbefore cell-code cellafter"
    );

    private static final Pattern LINKS = Pattern.compile("<w:hyperlink\\b[^>]*>.*?</w:hyperlink>", Pattern.DOTALL);

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final String NAVY_FRAME = "w:sz=\"8\" w:space=\"0\" w:color=\"1B3A6B\"";

    private static final double TOLERANCE = 0.1;

    private static final double UNDERLINE_DISTANCE = 4;

    private static final double THIN_FRAME = 0.5;

    private static final List<Integer> NAVY = List.of(27, 58, 107);

    private static final List<Integer> PALE = List.of(180, 193, 212);

    @Test
    void formatsActualPandocLinksAndPreservesTheirDestinations(@TempDir Path root) {
        ConversionFixture fixture = new ConversionFixture(root, "linked-code");
        DocxArchive original = DocxArchive.read(fixture.archive());
        DocxArchive formatted = fixture.formatted();
        assertEquals(original.text("word/_rels/document.xml.rels"), formatted.text("word/_rels/document.xml.rels"));
        String document = formatted.text("word/document.xml");
        for (String example : TOKENS) {
            String run = run(document, example);
            assertTrue(run.contains(NAVY_FRAME), run);
            assertTrue(run.contains("<w:u w:val=\"none\" />"), run);
        }
        assertTrue(run(document, "plain-token").contains("w:color=\"B4C1D4\""));
        assertFalse(run(document, "ordinary-link").contains("<w:bdr"));
        assertTrue(run(document, "bold-token").contains("<w:b />"));
        assertFalse(run(document, "block-link").contains("<w:bdr"));
        assertTrue(document.contains("w:anchor=\"sample-target\""), document);
        assertTrue(WordRun.text(document).contains("prefix partial-token suffix"), document);
        assertTrue(run(formatted.text(FOOTNOTES), "note-token").contains(NAVY_FRAME));
        assertEquals(run(original.text(FOOTNOTES), "note-plain"), run(formatted.text(FOOTNOTES), "note-plain"));
        NORMALS.forEach(label -> assertNormalRun(document, label));
        assertMixedLinks(document);
        assertNormalRun(formatted.text(FOOTNOTES), "note-left");
        assertNormalRun(formatted.text(FOOTNOTES), "note-right");
        assertTrue(run(formatted.text(FOOTNOTES), "mixed-note-code").contains(NAVY_FRAME));
    }

    @Test
    @SneakyThrows
    void paintsNavyCodeFramesWithoutUnderlinesInTheActualPdf(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.carried("linked-code.adoc");
        new PdfConversion(
            new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input))),
            workspace.resources()
        ).into(root.resolve("linked-code.pdf"));
        StyledEngine.engine().requiring(workspace.carried("linked-code-evidence.rb").value().toString());
        JsonNode pages = new ObjectMapper().readTree(Files.readString(root.resolve("linked-code-evidence.json")));
        for (String example : TOKENS) {
            assertFrame(pages, example, 1, NAVY);
        }
        assertFrame(pages, "note-token", 1, NAVY);
        assertFrame(pages, "mixed-note-code", 1, NAVY);
        assertFrame(pages, "plain-token", THIN_FRAME, PALE);
        JsonNode page = page(pages, "ordinary-link");
        assertTrue(underlined(page, text(page, "ordinary-link")), page.toString());
        assertTrue(pages.valueStream().anyMatch(value -> !value.get("links").isEmpty()), pages.toString());
        assertWrappedFrames(pages);
        NORMALS.forEach(label -> assertNormalText(pages, label));
        assertNormalText(pages, "note-left");
        assertNormalText(pages, "note-right");
    }

    private static String run(String xml, String token) {
        return WordRun.runs().matcher(xml).results().map(MatchResult::group)
            .filter(value -> token.equals(WordRun.text(value))).findFirst().orElseThrow();
    }

    private static void assertMixedLinks(String document) {
        for (String label : MIXED_LABELS) {
            assertTrue(
                LINKS.matcher(document).results().anyMatch(link -> label.equals(WordRun.text(link.group()))), label
            );
        }
    }

    private static void assertNormalRun(String xml, String label) {
        String run = WordRun.runs().matcher(xml).results().map(MatchResult::group)
            .filter(value -> label.equals(WordRun.text(value).strip())).findFirst().orElseThrow();
        assertTrue(run.contains("w:val=\"Hyperlink\""), run);
        assertFalse(run.contains("<w:bdr"), run);
        assertFalse(run.contains("<w:u w:val=\"none\""), run);
    }

    private static void assertNormalText(JsonNode pages, String label) {
        JsonNode page = page(pages, label);
        JsonNode text = text(page, label);
        assertTrue(underlined(page, text), label);
        assertFalse(page.get("strokes").valueStream().anyMatch(stroke -> enclosing(stroke, text)), label);
    }

    private static JsonNode page(JsonNode pages, String token) {
        return pages.valueStream().filter(
            value -> value.get("text").valueStream().anyMatch(run -> token.equals(run.get("text").asString()))
        ).findFirst().orElseThrow();
    }

    private static JsonNode text(JsonNode page, String token) {
        return page.get("text").valueStream().filter(run -> token.equals(run.get("text").asString()))
            .findFirst().orElseThrow();
    }

    private static void assertFrame(JsonNode pages, String token, double width, List<Integer> color) {
        JsonNode page = page(pages, token);
        JsonNode text = text(page, token);
        JsonNode frame = page.get("strokes").valueStream().filter(stroke -> enclosing(stroke, text))
            .findFirst().orElseThrow();
        assertEquals(width, frame.get("width").asDouble(), TOLERANCE, frame.toString());
        assertEquals(color, frame.get("color").valueStream().map(JsonNode::asInt).toList(), frame.toString());
        assertFalse(underlined(page, text), token);
    }

    private static boolean enclosing(JsonNode stroke, JsonNode text) {
        return stroke.get("left").asDouble() <= text.get("left").asDouble() + TOLERANCE
            && stroke.get("right").asDouble() >= text.get("right").asDouble() - TOLERANCE
            && stroke.get("bottom").asDouble() < text.get("baseline").asDouble()
            && stroke.get("top").asDouble() > text.get("baseline").asDouble();
    }

    private static boolean underlined(JsonNode page, JsonNode text) {
        return page.get("strokes").valueStream().anyMatch(
            stroke -> stroke.get("top").equals(stroke.get("bottom"))
                && overlaps(stroke, text)
                && belowBaseline(stroke, text)
        );
    }

    private static boolean overlaps(JsonNode stroke, JsonNode text) {
        return stroke.get("left").asDouble() < text.get("right").asDouble() - TOLERANCE
            && stroke.get("right").asDouble() > text.get("left").asDouble() + TOLERANCE;
    }

    private static boolean belowBaseline(JsonNode stroke, JsonNode text) {
        return stroke.get("top").asDouble() < text.get("baseline").asDouble()
            && stroke.get("top").asDouble() > text.get("baseline").asDouble() - UNDERLINE_DISTANCE;
    }

    private static void assertWrappedFrames(JsonNode pages) {
        JsonNode page = page(pages, "long-linked-");
        JsonNode first = text(page, "long-linked-");
        JsonNode second = text(page, "identifier-with-");
        JsonNode upper = page.get("strokes").valueStream().filter(stroke -> enclosing(stroke, first))
            .findFirst().orElseThrow();
        JsonNode lower = page.get("strokes").valueStream().filter(stroke -> enclosing(stroke, second))
            .findFirst().orElseThrow();
        assertTrue(upper.get("bottom").asDouble() - lower.get("top").asDouble() > 2, page.toString());
    }
}
