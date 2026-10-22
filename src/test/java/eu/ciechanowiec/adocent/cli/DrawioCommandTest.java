package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The compiled command over isolated Git repositories and original image occurrences.
 */
class DrawioCommandTest {

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    private static final Path CORPUS = Path.of("src/test/resources/sources");

    private static final String ASSET = ".adocent/resources/visuals/graph.svg";

    private static final String INCLUDED = "chapters/part.adoc";

    private static final String IMAGE = "image::{asset}[Diagram]\n";

    private static final String ATTRIBUTES = ":imagesdir: .adocent/resources/visuals\n:asset: graph.svg\n\n";

    private static final String REFERENCE = "Diagram.DrawioReference";

    @TempDir
    private Path workspace;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void retainsIncludedImageLocationsRepeatedOccurrencesAndSourceBytes(String language) {
        CommandRun run = this.prepared(language);
        byte[] original = Files.readAllBytes(this.workspace.resolve(ASSET));
        run.document(INCLUDED, IMAGE + "\n" + IMAGE);
        Outcome outcome = run.perform(LINT, document(language), JSON);
        assertArrayEquals(original, Files.readAllBytes(this.workspace.resolve(ASSET)));
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        List<JsonNode> findings = drawio(outcome);
        assertEquals(
            List.of(REFERENCE, REFERENCE), findings.stream().map(node -> node.required("rule").asString()).toList()
        );
        assertEquals(List.of(1, 3), findings.stream().map(node -> node.required("line").asInt()).toList());
        assertTrue(findings.stream().allMatch(node -> INCLUDED.equals(node.required("path").asString())));
        assertTrue(findings.stream().allMatch(node -> node.required("message").asString().contains(ASSET)));
        assertEquals(findings, drawio(run.perform(LINT, document(language), JSON)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void keepsSuppressionLocalToAnImageOccurrence(String language) {
        CommandRun run = this.prepared(language);
        run.document(
            INCLUDED, "// This broken source demonstrates a local exception.\n"
                + "// adocent-disable-next-line " + REFERENCE + "\n" + IMAGE + "\n" + IMAGE
        );
        List<JsonNode> findings = drawio(run.perform(LINT, document(language), JSON));
        assertEquals(List.of(5), findings.stream().map(node -> node.required("line").asInt()).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void readsUpdatedAssetBytesOnTheNextRun(String language) {
        CommandRun run = this.prepared(language);
        assertEquals(1, drawio(run.perform(LINT, document(language), JSON)).size());
        Files.write(
            this.workspace.resolve(ASSET), Files.readAllBytes(
                CORPUS.resolve("drawio-valid-negative-position." + language + ".svg")
            )
        );
        assertEquals(List.of(), drawio(run.perform(LINT, document(language), JSON)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void keepsDataUriAttributesFromReadingImagesDuringParsing(String language) {
        CommandRun run = this.prepared(language);
        run.document(document(language), ":data-uri:\n" + ATTRIBUTES + "include::" + INCLUDED + "[]\n");
        assertEquals(1, drawio(run.perform(LINT, document(language), JSON)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void checksReferencedPngSourceThroughTheCompiledCommand(String language) {
        CommandRun run = this.prepared(language);
        Files.write(
            this.workspace.resolve(ASSET.replace(".svg", ".png")), Files.readAllBytes(
                Path.of("src/test/resources/drawio/transport/invalid-reference-transport-only.drawio.png")
            )
        );
        run.document(
            document(language), ATTRIBUTES.replace("graph.svg", "graph.png") + "include::" + INCLUDED + "[]\n"
        );
        List<JsonNode> findings = drawio(run.perform(LINT, document(language), JSON));
        assertEquals(List.of(REFERENCE), findings.stream().map(node -> node.required("rule").asString()).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void leavesOtherImageFormatsOutsideDiagramAssessment(String language) {
        CommandRun run = this.prepared(language);
        run.document(document(language), "image::unassessed.jpg[Diagram]\n");
        assertEquals(List.of(), drawio(run.perform(LINT, document(language), JSON)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void deduplicatesRepeatedInclusionsAtTheirSharedPhysicalSourceLocation(String language) {
        CommandRun run = this.prepared(language);
        run.document(document(language), ATTRIBUTES + "include::" + INCLUDED + "[]\n\ninclude::" + INCLUDED + "[]\n");
        List<JsonNode> findings = drawio(run.perform(LINT, document(language), JSON));
        assertEquals(1, findings.size());
        assertEquals(INCLUDED, findings.getFirst().required("path").asString());
        assertEquals(1, findings.getFirst().required("line").asInt());
        assertEquals(findings, drawio(run.perform(LINT, document(language), JSON)));
        run.document(
            INCLUDED, "// This repeated source demonstrates one physical exception.\n"
                + "// adocent-disable-next-line " + REFERENCE + "\n" + IMAGE
        );
        assertEquals(List.of(), drawio(run.perform(LINT, document(language), JSON)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void leavesRemoteImagesOutsideDiagramAssessment(String language) {
        CommandRun run = this.prepared(language);
        run.document(
            INCLUDED, """
                image::https://example.invalid/graph.svg[Diagram]

                image::http://example.invalid/graph.drawio.png[Diagram]

                image:://example.invalid/graph.svg[Diagram]

                image::data:image/svg+xml;base64,PHN2Zy8+[Diagram]
                """
        );
        Outcome outcome = run.perform(LINT, document(language), JSON);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals(List.of(), drawio(outcome));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void keepsOtherImageChecksOnRemoteImages(String language) {
        CommandRun run = this.prepared(language);
        run.document(INCLUDED, "image::https://example.invalid/pool.png[]\n");
        assertEquals(List.of("Markup.AltText"), markup(run.perform(LINT, document(language), JSON)));
        String introduction = "en".equals(language)
            ? "The following figure shows the gate."
            : "Poniższy rysunek przedstawia bramę.";
        run.document(INCLUDED, introduction + "\n\nimage::https://example.invalid/gate.svg[Map]\n");
        assertEquals(List.of("Markup.FigureCaption"), markup(run.perform(LINT, document(language), JSON)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void assessesLocalImagesWhoseNamesResembleAddresses(String language) {
        CommandRun run = this.prepared(language);
        Files.move(this.workspace.resolve(ASSET), this.workspace.resolve(ASSET.replace("graph", "https-graph")));
        run.document(
            document(language), ATTRIBUTES.replace("graph.svg", "https-graph.svg") + "include::" + INCLUDED + "[]\n"
        );
        List<JsonNode> findings = drawio(run.perform(LINT, document(language), JSON));
        assertEquals(List.of(REFERENCE), findings.stream().map(node -> node.required("rule").asString()).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "symlink", "outside", "unresolved"})
    @SneakyThrows
    void reportsAnIncompleteAssessmentForUnreadableOrUnsafeImagePaths(String scenario) {
        CommandRun run = this.prepared("en");
        switch (scenario) {
            case "missing" -> Files.delete(this.workspace.resolve(ASSET));
            case "symlink" -> {
                Path target = this.workspace.resolve("actual.svg");
                Files.move(this.workspace.resolve(ASSET), target);
                Files.createSymbolicLink(this.workspace.resolve(ASSET), target);
            }
            case "outside" -> run.document(
                document("en"), "image::" + this.workspace.resolveSibling("outside.svg") + "[Diagram]\n"
            );
            case "unresolved" -> run.document(document("en"), "image::{undefined}/graph.svg[Diagram]\n");
            case null, default -> throw new IllegalArgumentException(scenario);
        }
        Outcome outcome = run.perform(LINT, document("en"), JSON);
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.output());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
    }

    @SneakyThrows
    private CommandRun prepared(String language) {
        CommandRun run = CommandRun.inRepositoryAt(this.workspace).initialized();
        run.withoutFragmentRules();
        run.document(document(language), ATTRIBUTES + "include::" + INCLUDED + "[]\n");
        run.document(INCLUDED, IMAGE);
        Files.write(
            this.workspace.resolve(ASSET), Files.readAllBytes(
                CORPUS.resolve("drawio-missing-terminal." + language + ".svg")
            )
        );
        return run;
    }

    private static List<JsonNode> drawio(Outcome outcome) {
        JsonNode findings = JsonMapper.shared().readTree(outcome.output()).required("findings");
        return StreamSupport.stream(findings.spliterator(), false)
            .filter(node -> node.required("rule").asString().startsWith("Diagram.Drawio")).toList();
    }

    private static List<String> markup(Outcome outcome) {
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        JsonNode findings = JsonMapper.shared().readTree(outcome.output()).required("findings");
        return StreamSupport.stream(findings.spliterator(), false).map(node -> node.required("rule").asString())
            .filter(rule -> rule.startsWith("Markup.")).toList();
    }

    private static String document(String language) {
        return "document." + language + ".adoc";
    }
}
