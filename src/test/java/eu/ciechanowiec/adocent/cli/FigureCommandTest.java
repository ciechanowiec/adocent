package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.NativeVisual;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete default verdicts retain the distinctions between figures, captions and text alternatives.
 */
class FigureCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String IMAGE = "image::../bibliography/gate.svg";

    private static final String CAPTION = "Markup.FigureCaption";

    private static final String ALT = "Markup.AltText";

    private static final String ENGLISH = "en";

    private static final String NEWLINE = "\n";

    private static final String DRAWING = "....\n+---+     +---+\n| A |---->| B |\n+---+     +---+\n....";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void rejectsTheMissingCaptionOfAnExplicitImageFigureAndRestoresIt(String language) {
        String title = title(language);
        String original = declaration(language) + "\n\n." + title + NEWLINE + IMAGE + "[Map of the gate]";
        CommandRun run = this.prepared(language, original);
        NativeVisual visual = this.visuals(language).getFirst();
        assertTrue(visual.origin().figure());
        assertEquals(Optional.of(title), visual.caption().text());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        this.mutate(run, language, new Change(original, original.replace("." + title + NEWLINE, "")), List.of(CAPTION));
    }

    @ParameterizedTest
    @MethodSource("emptyAlternatives")
    void rejectsResolvedEmptyAltWithoutUsingItsCaptionAsAnAlternative(String language, String attributes) {
        String original = "." + title(language) + NEWLINE + IMAGE + "[\"Gate, inlet\"]";
        CommandRun run = this.prepared(language, original);
        assertEquals(Optional.of("Gate, inlet"), this.visuals(language).getFirst().image().orElseThrow().alt());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        String changed = "." + title(language) + NEWLINE + IMAGE + "[" + attributes + "]";
        this.mutate(run, language, new Change(original, changed), List.of(ALT));
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void retainsAttributeExpansionAndItsEmptyValueMutation(String language) {
        String original = ":figure-alt: Gate\n\n." + title(language) + NEWLINE + IMAGE + "[alt=\"{figure-alt}\"]";
        CommandRun run = this.prepared(language, original);
        assertEquals(Optional.of("Gate"), this.visuals(language).getFirst().image().orElseThrow().alt());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        this.mutate(
            run, language, new Change(original, original.replace(":figure-alt: Gate", ":figure-alt:")),
            List.of(ALT)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void requiresACaptionForAnActualDrawingAndKeepsItsIdentityAfterTitleRemoval(String language) {
        String original = "." + title(language) + NEWLINE + DRAWING;
        CommandRun run = this.prepared(language, original);
        assertEquals(1, this.model(language).facts().diagrams().size());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        this.mutate(run, language, new Change(original, DRAWING), List.of(CAPTION));
    }

    @Test
    void preservesQualifiedAndUnassessedEnclosingTitleOwnership() {
        String explanation = "Each arrow points from the input to the store.";
        String original = ".Data transfer\n====\n" + DRAWING + "\n\n" + explanation + "\n====";
        CommandRun run = this.prepared(ENGLISH, original);
        assertEquals(Optional.of("Data transfer"), this.visuals(ENGLISH).getFirst().caption().text());
        assertTrue(this.visuals(ENGLISH).getFirst().caption().assessed());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        String unknown = original.replace(explanation, "The gate is open.");
        this.write(run, ENGLISH, new Change(original, unknown));
        assertTrue(this.visuals(ENGLISH).getFirst().origin().figure());
        assertFalse(this.visuals(ENGLISH).getFirst().caption().assessed());
        assertEquals(Optional.empty(), this.visuals(ENGLISH).getFirst().caption().text());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        this.write(run, ENGLISH, new Change(unknown, original));
        assertEquals(Optional.of("Data transfer"), this.visuals(ENGLISH).getFirst().caption().text());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        String other = original.replace(explanation, "[source,text]\n----\noutput\n----");
        this.mutate(run, ENGLISH, new Change(original, other), List.of(CAPTION));
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void leavesAnAssociatedProseRouteUnassessedInsteadOfRequiringBothAlternatives(String language) {
        String explanation = "pl".equals(language) ? "Ten rysunek przedstawia bramę." : "This figure shows the gate.";
        String original = "." + title(language) + NEWLINE + IMAGE + "[]\n\n" + explanation;
        CommandRun run = this.prepared(language, original);
        NativeVisual visual = this.visuals(language).getFirst();
        assertTrue(visual.image().orElseThrow().associatedProse());
        assertEquals(Optional.empty(), visual.image().orElseThrow().alt());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        this.mutate(run, language, new Change(original, original.replace("\n\n" + explanation, "")), List.of(ALT));
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void keepsUnmarkedImageCaptionIntentAndExplicitDecorationSeparate(String language) {
        String declaration = ("pl".equals(language) ? "Poniższy obraz jest dekoracyjny."
            : "The following image is decorative.") + "\n\n";
        String original = IMAGE + "[Map of the gate]\n\n" + declaration + IMAGE + "[alt=\"\",role=\"decorative\"]";
        CommandRun run = this.prepared(language, original);
        assertEquals(
            List.of(false, false), this.visuals(language).stream().map(visual -> visual.origin().figure()).toList()
        );
        assertTrue(this.visuals(language).getLast().image().orElseThrow().decorative());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        this.mutate(run, language, new Change(original, original.replace(declaration, "")), List.of(ALT));
    }

    @Test
    void keepsDisplayedImageMacrosOutsideNativeFigureAndAltChecks() {
        CommandRun run = this.prepared(ENGLISH, "[source,asciidoc]\n----\n" + IMAGE + "[alt=\"\"]\n----");
        assertEquals(List.of(), this.visuals(ENGLISH));
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @Test
    void preservesTheIndependentHistoricalInlineImageSubset() {
        String original = IMAGE.replace("image::", "image:") + "[Gate]";
        CommandRun run = this.prepared(ENGLISH, original);
        assertEquals(List.of(), this.visuals(ENGLISH));
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        Change empty = new Change(original, original.replace("[Gate]", "[]"));
        this.write(run, ENGLISH, empty);
        assertEquals(List.of(), this.visuals(ENGLISH));
        assertEquals(List.of(ALT), rules(CitationFormCommandTest.findings(run, ENGLISH)));
        this.restore(run, ENGLISH, empty);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void retainsIncludedImageCoordinatesThroughAnAltMutationAndRestoration() {
        String include = "include::image.adoc[]";
        String row = IMAGE + "[alt=\"\"]";
        CommandRun run = this.prepared(ENGLISH, include);
        Path file = this.root.resolve("bibliography/image.adoc");
        Files.writeString(file, row + NEWLINE);
        QualifierRetirementCommandTest.configured(run, ENGLISH, row);
        List<JsonNode> first = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(List.of(ALT), rules(first));
        assertEquals("bibliography/image.adoc", first.getFirst().get("path").asString());
        assertEquals(1, first.getFirst().get("line").asInt());
        assertEquals(1, first.getFirst().get("column").asInt());
        Files.writeString(file, IMAGE + "[Map]\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, IMAGE + "[Map]");
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        Files.writeString(file, row + NEWLINE);
        QualifierRetirementCommandTest.configured(run, ENGLISH, row);
        assertEquals(first, CitationFormCommandTest.findings(run, ENGLISH));
    }

    private void mutate(CommandRun run, String language, Change change, List<String> expected) {
        this.write(run, language, change);
        assertFalse(this.visuals(language).isEmpty());
        List<JsonNode> actual = CitationFormCommandTest.findings(run, language);
        assertEquals(expected, rules(actual));
        assertEquals(
            expected.stream().map(_ -> "error").toList(),
            actual.stream().map(row -> row.get("severity").asString()).toList()
        );
        this.restore(run, language, change);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }

    @SneakyThrows
    private void restore(CommandRun run, String language, Change change) {
        Path file = this.root.resolve(INCLUDED);
        Files.writeString(file, Files.readString(file).replace(change.changed(), change.original()));
        QualifierRetirementCommandTest.configured(run, language, change.original());
    }

    @SneakyThrows
    private void write(CommandRun run, String language, Change change) {
        Path file = this.root.resolve(INCLUDED);
        Files.writeString(file, Files.readString(file).replace(change.original(), change.changed()));
        QualifierRetirementCommandTest.configured(run, language, change.changed());
    }

    @SneakyThrows
    private CommandRun prepared(String language, String body) {
        CommandRun run = QualifierRetirementCommandTest.prepared(this.root, language, body);
        Files.writeString(
            this.root.resolve("bibliography/gate.svg"),
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"50\">"
                + "<text x=\"10\" y=\"20\">gate</text></svg>\n"
        );
        return run;
    }

    private List<NativeVisual> visuals(String language) {
        return this.model(language).facts().structure().references().visuals();
    }

    private ParsedDocument model(String language) {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchiveIdentityCommandTest.document(language))),
            "pl".equals(language) ? Language.POLISH : Language.ENGLISH
        ).parsed();
    }

    private static Stream<Arguments> emptyAlternatives() {
        return Stream.of("", "\"\"", "alt=\"\"", "Map,alt=\"\"", "alt=\" \"")
            .flatMap(attributes -> Stream.of(ENGLISH, "pl").map(language -> Arguments.of(language, attributes)));
    }

    private static String title(String language) {
        return "pl".equals(language) ? "Mapa bramy" : "Map of the gate";
    }

    private static String declaration(String language) {
        return "pl".equals(language) ? "Poniższy rysunek przedstawia bramę." : "The following figure shows the gate.";
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }

    private record Change(String original, String changed) {
    }
}
