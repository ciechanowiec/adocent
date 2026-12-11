package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete native lint verdicts for a recognised drawing's relevant-field mutations and restorations.
 */
class DiagramGeometryCommandTest {

    private static final String BOXES
        = "+-------+     +-------+\n| input |---->| store |\n+-------+     +-------+";

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final List<Integer> WALL_COLUMNS = List.of(62, 62, 62);

    private static final List<Integer> SHIFTED_CORNERS = List.of(33, 33, 47, 61, 61);

    private static final String LABELLED = new CarriedResource(
        "/fixtures/Diagram/BoxAlignment/labelled-flow.txt"
    ).text().stripTrailing();

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource({"en,literal", "pl,listing"})
    void rejectsShiftedWallsAndBordersBesideConnectorLabels(String language, String kind) {
        String original = block(LABELLED, kind);
        CommandRun run = SentenceProject.prepared(this.root, language, original);
        assertEquals(1, model(language).facts().diagrams().size());
        assertEquals(List.of(), findings(run, language));
        List<JsonNode> walls = mutate(
            run, language,
            new Change(
                original, block(LABELLED.replace("Archive bureau            |", "Archive bureau             |"), kind)
            ),
            List.of("Diagram.CornerSupport", "Diagram.JunctionSupport", "Diagram.BoxAlignment")
        );
        assertEquals(WALL_COLUMNS, walls.stream().map(row -> row.get("column").asInt()).toList());
        List<JsonNode> borders = mutate(
            run, language,
            new Change(
                original, block(
                    LABELLED.replace(
                        "                                 +-------------+",
                        "                                +-------------+"
                    ),
                    kind
                )
            ),
            List.of(
                "Diagram.CornerSupport", "Diagram.JunctionSupport",
                "Diagram.CornerSupport",
                "Diagram.CornerSupport", "Diagram.JunctionSupport"
            )
        );
        assertEquals(SHIFTED_CORNERS, borders.stream().map(row -> row.get("column").asInt()).toList());
    }

    @ParameterizedTest
    @CsvSource({"en,literal", "pl,literal", "en,listing", "pl,listing"})
    void preservesIdentityAndDefaultErrorsThroughLabelDirectionAndEndpointMutations(String language, String kind) {
        String original = block(BOXES, kind);
        CommandRun run = SentenceProject.prepared(this.root, language, original);
        assertEquals(List.of(), findings(run, language));
        assertEquals(1, model(language).facts().diagrams().size());
        mutate(
            run, language, new Change(original, block(BOXES.replace("store", "     "), kind)),
            List.of("Diagram.ElementLabels", "Diagram.ArrowEndpoints")
        );
        mutate(
            run, language, new Change(original, block(BOXES.replace("---->", "<--->"), kind)),
            List.of("Diagram.ArrowDirection")
        );
        mutate(
            run, language, new Change(original, block("+-------+\n| input |---->\n+-------+", kind)),
            List.of("Diagram.ArrowEndpoints")
        );
        mutate(run, language, new Change(original, block(BOXES.replace("store", "$    "), kind)), List.of());
    }

    @ParameterizedTest
    @CsvSource({"en,literal", "pl,listing"})
    void rejectsShortSequenceDriftAndTwoHeadsWithoutACenteringRule(String language, String kind) {
        String sequence = "alpha  beta\n|      |\n|----->|\n|      |";
        String original = block(sequence, kind);
        CommandRun run = SentenceProject.prepared(this.root, language, original);
        assertEquals(List.of(), findings(run, language));
        mutate(
            run, language, new Change(original, block(sequence + "\n|     |", kind)),
            List.of("Diagram.LifelineAlignment")
        );
        mutate(
            run, language, new Change(original, block(sequence.replace("----->", "<---->"), kind)),
            List.of("Diagram.ArrowDirection")
        );
        mutate(
            run, language, new Change(original, block(sequence + "\n|----->", kind)),
            List.of("Diagram.ArrowEndpoints")
        );
    }

    @ParameterizedTest
    @CsvSource({"en,literal", "pl,listing"})
    void keepsParticipantNamesOutsideArrowGeometry(String language, String kind) {
        String body = block("client  server\n|       |\n|------>|\n|       |", kind);
        CommandRun run = SentenceProject.prepared(this.root, language, body);
        assertEquals(1, model(language).facts().diagrams().size());
        assertEquals(List.of(), findings(run, language));
    }

    @Test
    void preservesExplicitlyDifferentConnectorKindsWithoutInferringTheirMeaning() {
        String body = "The first arrow represents a request. The second arrow represents a reply.\n\n"
            + block(BOXES + "\n\n" + BOXES.replace("---->", "====>"), "literal");
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, body);
        assertEquals(List.of(), model(ENGLISH).facts().diagrams());
        assertEquals(List.of(), findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void retainsThePhysicalSourceOfAnIncludedArrowMutation() {
        String include = "include::row.adoc[]";
        String drawing = "+-------+     +-------+\n" + include + "\n+-------+     +-------+";
        String row = "| input |<--->| store |";
        String body = block(drawing, "literal");
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, body);
        Path file = this.root.resolve("bibliography/row.adoc");
        Files.writeString(file, row + "\n");
        SentenceProject.configured(run, ENGLISH, body.replace(include, row));
        List<JsonNode> found = findings(run, ENGLISH);
        assertEquals(1, model(ENGLISH).facts().diagrams().size());
        assertEquals(List.of("Diagram.ArrowDirection"), rules(found));
        JsonNode finding = found.getFirst();
        assertEquals("bibliography/row.adoc", finding.get("path").asString());
        assertEquals(1, finding.get("line").asInt());
        assertEquals(10, finding.get("column").asInt());
        Files.writeString(file, row.replace("<--->", "---->") + "\n");
        SentenceProject.configured(run, ENGLISH, body.replace(include, row.replace("<--->", "---->")));
        assertEquals(List.of(), findings(run, ENGLISH));
        Files.writeString(file, row + "\n");
        SentenceProject.configured(run, ENGLISH, body.replace(include, row));
        assertEquals(found, findings(run, ENGLISH));
    }

    @SneakyThrows
    private List<JsonNode> mutate(CommandRun run, String language, Change change, List<String> expected) {
        Path input = this.root.resolve(INCLUDED);
        String saved = Files.readString(input);
        Files.writeString(input, saved.replace(change.original(), change.changed()));
        SentenceProject.configured(run, language, change.changed());
        assertEquals(1, model(language).facts().diagrams().size());
        List<JsonNode> actual = findings(run, language);
        assertEquals(expected, rules(actual));
        assertEquals(
            expected.stream().map(_ -> "error").toList(),
            actual.stream().map(row -> row.get("severity").asString()).toList()
        );
        assertEquals(
            expected.stream().map(_ -> INCLUDED).toList(),
            actual.stream().map(row -> row.get("path").asString()).toList()
        );
        Files.writeString(input, saved);
        SentenceProject.configured(run, language, change.original());
        assertEquals(1, model(language).facts().diagrams().size());
        assertEquals(List.of(), findings(run, language));
        return actual;
    }

    private ParsedDocument model(String language) {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchivedSourceProject.document(language))),
            "pl".equals(language) ? Language.POLISH : Language.ENGLISH
        ).parsed();
    }

    private static List<JsonNode> findings(CommandRun run, String language) {
        return LintAnswer.findings(run, language);
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }

    private static String block(String content, String kind) {
        return ".Diagram\n" + ("listing".equals(kind) ? "[source,text]\n----\n" + content + "\n----"
            : "....\n" + content + "\n....");
    }

    private record Change(String original, String changed) {
    }
}
