package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Original synthetic graph bytes, assessed before an editor can repair their defects.
 */
class DrawioCorpusTest {

    private static final Path ROOT = Path.of("src/test/resources/drawio");

    private static final Map<String, String> FAILURES = Map.of(
        "duplicate-id", "DrawioDuplicateId", "missing-terminal", "DrawioReference",
        "missing-parent", "DrawioReference", "parent-cycle", "DrawioHierarchy",
        "nonfinite-coordinate", "DrawioGeometry", "nonfinite-waypoint", "DrawioGeometry",
        "negative-width", "DrawioGeometry", "malformed-xml", "DrawioParse"
    );

    @ParameterizedTest
    @MethodSource("failures")
    @SneakyThrows
    void diagnosesTheOriginalSourceDefectInBothLanguages(Path source, String rule) {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(Files.readString(source));
        assertTrue(result.supported());
        assertEquals(List.of(rule), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @MethodSource("controls")
    @SneakyThrows
    void acceptsIntentionalGeometryAndLeavesVisualCandidatesUnreported(Path source) {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(Files.readString(source));
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"valid-raw-model.xml", "valid-compressed.drawio"})
    @SneakyThrows
    void decodesTheDeclaredModelEncodings(String name) {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(
            Files.readString(ROOT.resolve("transport").resolve(name))
        );
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "svg"})
    @SneakyThrows
    void extractsSourceFromTheTransportShellWithoutReadingItAsVisualEvidence(String suffix) {
        byte[] bytes = Files.readAllBytes(ROOT.resolve("transport/valid-transport-only.drawio." + suffix));
        DrawioAssessment result = new DrawioAsset(suffix, new DrawioBudget()).assessed(bytes);
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid-reference-transport-only.drawio.png", "invalid-png-crc.drawio.png"})
    @SneakyThrows
    void distinguishesContainerCorruptionFromMissingGraphReferences(String name) {
        byte[] bytes = Files.readAllBytes(ROOT.resolve("transport").resolve(name));
        DrawioAssessment result = new DrawioAsset("png", new DrawioBudget()).assessed(bytes);
        String expected = name.contains("crc") ? "DrawioParse" : "DrawioReference";
        assertEquals(List.of(expected), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    private static Stream<Arguments> failures() {
        return Stream.of("en", "pl").flatMap(
            language -> FAILURES.entrySet().stream()
                .map(
                    entry -> Arguments.of(ROOT.resolve(language).resolve(entry.getKey() + ".drawio"), entry.getValue())
                )
        );
    }

    private static Stream<Path> controls() {
        return Stream.of("en", "pl").flatMap(language -> in(language).stream());
    }

    @SneakyThrows
    private static List<Path> in(String language) {
        try (Stream<Path> files = Files.list(ROOT.resolve(language))) {
            return files.filter(file -> !FAILURES.containsKey(file.getFileName().toString().replace(".drawio", "")))
                .sorted().toList();
        }
    }
}
