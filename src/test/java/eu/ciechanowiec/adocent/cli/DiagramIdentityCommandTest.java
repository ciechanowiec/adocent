package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentBody;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.diagram.DiagramChecks;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class DiagramIdentityCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String CHARSET = "Diagram.Charset";

    private static final String ASCII
        = new CarriedResource("/fixtures/Diagram/Charset/museum-ascii.txt").text().stripTrailing();

    private static final String UNICODE
        = new CarriedResource("/fixtures/Diagram/Charset/museum-unicode.txt").text().stripTrailing();

    private static final String MESSAGE = "The diagram contains a non-ASCII character; draw the diagram using ASCII";

    private static final String SMALL = "+-------+     +-------+\n| input |---->| store |\n+-------+     +-------+";

    private static final String APPLICATION = "include::drawing.adoc[]";

    private static final String SEQUENCE
        = "alpha    beta\n  |        |\n  |------->|\n  |        |\n  |<-------|\n  |       |";

    private static final String LITERAL = "literal";

    private static final String CORNER = Character.toString(0x250C);

    private static final String ACCENTED = Character.toString(0x00E9);

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource({"en,literal,light", "en,listing,light", "pl,literal,light", "pl,listing,light", "en,literal,double"})
    void rejectsUnicodeInAnActualMuseumDrawingAndPreservesItsAsciiCounterpart(
        String language, String kind, String style
    ) {
        String drawing = "double".equals(style)
            ? new CarriedResource("/fixtures/Diagram/Charset/museum-double.txt").text().stripTrailing() : UNICODE;
        CommandRun run = prepared(language, block(drawing, kind));
        List<JsonNode> findings = findings(run, language);
        assertEquals(List.of(CHARSET), rules(findings));
        assertCharsetLocation(
            findings.getFirst(), INCLUDED, location(Character.toString(drawing.stripLeading().codePointAt(0)))
        );
        assertEquals(1, model(language).body().diagrams().size());
        restored(run, language, block(drawing, kind), block(ASCII, kind));
    }

    @ParameterizedTest
    @ValueSource(strings = {LITERAL, "listing"})
    void recognisesAnUntitledConnectedDrawing(String kind) {
        assertEquals(List.of(), findings(prepared(ENGLISH, block(SMALL, kind)), ENGLISH));
        assertEquals(1, model(ENGLISH).body().diagrams().size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "+-", "1 + 2 = 3\n5 - 2 = 3",
            "+-------+\n| ready |\n+-------+",
            "+------+-------+\n| name | value |\n+------+-------+\n| cpu  | 20    |\n+------+-------+",
            "+-------+     +-------+\n| input |-----| store |\n+-------+     +-------+",
            "+---+\n| A |\n+---+\n  |\n  |\n+---+\n| B |\n+---+",
            "alpha    beta\n|        |\n|        |\n|        |",
            "alpha    beta\n|\n|"
        }
    )
    void leavesUnsupportedShapesAndLiteralOutputUnclassified(String text) {
        assertEquals(List.of(), findings(prepared(ENGLISH, block(text, LITERAL)), ENGLISH));
        assertEquals(List.of(), model(ENGLISH).body().diagrams());
    }

    @ParameterizedTest
    @ValueSource(ints = {0x00E9, 0x2193})
    void rejectsNonAsciiLabelsAndArrowsInTheCompleteDefaultVerdict(int point) {
        String glyph = Character.toString(point);
        String drawing = Character.isLetter(point) ? ASCII.replace("museum director", "mus" + glyph + "um director")
            : ASCII.replaceFirst(" {14}v", "              " + glyph);
        List<JsonNode> findings = findings(prepared(ENGLISH, block(drawing, LITERAL)), ENGLISH);
        assertEquals(List.of(CHARSET), rules(findings));
        assertCharsetLocation(findings.getFirst(), INCLUDED, location(glyph));
    }

    @Test
    void preservesAnOrdinaryUnicodeStatusBox() {
        String output = new CarriedResource("/fixtures/Diagram/Charset/status-unicode.txt").text().stripTrailing();
        assertEquals(List.of(), findings(prepared(ENGLISH, block(output, LITERAL)), ENGLISH));
        assertEquals(List.of(), model(ENGLISH).body().diagrams());
    }

    @ParameterizedTest
    @ValueSource(strings = {"python", "asciidoc"})
    void preservesDisplayedCodeAndMarkupContainingADrawing(String language) {
        String content = "python".equals(language) ? "drawing = \"\"\"\n" + UNICODE + "\n\"\"\"\nprint(drawing)"
            : "= Museum\n\n" + block(ASCII, LITERAL);
        String written = "[source," + language + "]\n----\n" + content + "\n----";
        assertEquals(List.of(), findings(prepared(ENGLISH, written), ENGLISH));
        assertEquals(List.of(), model(ENGLISH).body().diagrams());
    }

    @Test
    void retainsMalformedDeclaredDrawingFindingsWithoutTreatingEveryBoxAsADiagram() {
        String body = block("+-------+\n| input\n+-------+", LITERAL).replace(".Diagram\n", ".Diagram of Roles\n");
        List<JsonNode> findings = findings(prepared(ENGLISH, body), ENGLISH);
        assertEquals(
            List.of(
                "Diagram.CornerSupport", "Diagram.JunctionSupport", "Diagram.BoxAlignment",
                "Diagram.CornerSupport", "Diagram.JunctionSupport"
            ), rules(findings)
        );
        assertEquals(1, model(ENGLISH).body().diagrams().size());
        assertEquals(List.of(9, 9, 9, 9, 9), findings.stream().map(row -> row.get("column").asInt()).toList());
    }

    @Test
    void keepsExistingSequenceGeometryActiveForActualParticipantAndArrowStructure() {
        List<JsonNode> findings = findings(prepared(ENGLISH, block(SEQUENCE, LITERAL)), ENGLISH);
        assertEquals(List.of("Diagram.LifelineAlignment"), rules(findings));
        assertEquals(1, model(ENGLISH).body().diagrams().size());
    }

    @Test
    void preservesSignificantRawWhitespaceAndItsExistingDiagramErrors() {
        String drawing = SMALL.replace("| input |", "|\tinput |").replace("| store |", "| store |  ");
        List<JsonNode> findings = findings(prepared(ENGLISH, block(drawing, LITERAL)), ENGLISH);
        assertEquals(List.of("Diagram.Tabs", "Diagram.TrailingSpace"), rules(findings));
        assertEquals(
            List.of(2, SMALL.lines().toList().get(1).length() + 1),
            findings.stream().map(row -> row.get("column").asInt()).toList()
        );
        assertEquals(drawing.lines().toList(), model(ENGLISH).body().diagrams().getFirst().lines());
    }

    @Test
    @SneakyThrows
    void retainsRepeatedIncludeOwnershipAndRestoresTheCodeContext() {
        String body = ". The first view shows the roles.\n+\n.Diagram\n....\n" + APPLICATION
            + "\n....\n\n. The second view shows source code.\n+\n.Diagram\n[source,python]\n----\ndrawing = \"\"\"\n"
            + APPLICATION + "\n\"\"\"\n----";
        CommandRun run = prepared(ENGLISH, body);
        Path drawing = this.root.resolve("bibliography/drawing.adoc");
        Files.writeString(drawing, UNICODE + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, body.replace(APPLICATION, UNICODE));
        List<Block> blocks = model(ENGLISH).body().blocks();
        assertEquals(2, blocks.size());
        assertTrue(blocks.getFirst().origin().orElseThrow().diagram());
        assertFalse(blocks.getLast().origin().orElseThrow().diagram());
        assertTrue(
            blocks.getFirst().origin().orElseThrow().position() < blocks.getLast().origin().orElseThrow().position()
        );
        List<JsonNode> original = findings(run, ENGLISH);
        assertEquals(List.of(CHARSET), rules(original));
        assertCharsetLocation(
            original.getFirst(), "bibliography/drawing.adoc", new Place(
                1, UNICODE.indexOf(CORNER) + 1
            )
        );
        String changed = body.replace("drawing = \"\"\"\n", "").replace("\n\"\"\"", "")
            .replace("[source,python]", "[source,text]");
        Path input = this.root.resolve(INCLUDED);
        String saved = Files.readString(input);
        Files.writeString(input, saved.replace(body, changed));
        QualifierRetirementCommandTest.configured(run, ENGLISH, changed.replace(APPLICATION, UNICODE));
        Document two = model(ENGLISH);
        assertEquals(2, two.body().diagrams().size());
        assertEquals(
            2, new DiagramChecks().all().stream()
                .filter(check -> "Charset".equals(check.id().name()))
                .mapToLong(check -> check.findings(two).size()).sum()
        );
        assertEquals(List.of(CHARSET), rules(findings(run, ENGLISH)));
        Files.writeString(input, saved);
        QualifierRetirementCommandTest.configured(run, ENGLISH, body.replace(APPLICATION, UNICODE));
        assertEquals(original, findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void retainsAnIncludedCharacterBeyondTheBlocksClippedPhysicalSpan() {
        String included = "include::row.adoc[]";
        String row = "| " + ACCENTED + "put  |---->| store |";
        String body = block("+-------+     +-------+\n" + included + "\n+-------+     +-------+", LITERAL);
        CommandRun run = prepared(ENGLISH, body);
        Path source = this.root.resolve("bibliography/row.adoc");
        Files.writeString(source, row + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, body.replace(included, row));
        Block drawing = model(ENGLISH).body().diagrams().getFirst();
        assertEquals(Path.of(INCLUDED), drawing.span().path());
        assertEquals(drawing.span().startLine(), drawing.span().endLine());
        List<JsonNode> original = findings(run, ENGLISH);
        assertEquals(List.of(CHARSET), rules(original));
        assertCharsetLocation(original.getFirst(), "bibliography/row.adoc", new Place(1, 3));
        String ascii = row.replace(ACCENTED, "e");
        Files.writeString(source, ascii + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, body.replace(included, ascii));
        assertEquals(List.of(), findings(run, ENGLISH));
        Files.writeString(source, row + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, body.replace(included, row));
        assertEquals(original, findings(run, ENGLISH));
    }

    @Test
    void preservesLegacyConstructionWithoutInventingNativeDrawingEvidence() {
        prepared(ENGLISH, block(SMALL, LITERAL));
        Block nativeBlock = model(ENGLISH).body().diagrams().getFirst();
        Block legacy = new Block(
            nativeBlock.kind(), nativeBlock.languageTag(), nativeBlock.lines(), nativeBlock.span()
        );
        DocumentBody body = new DocumentBody(List.of(), List.of(), List.of(), List.of(legacy), List.of());
        assertEquals(nativeBlock.lines(), legacy.lines());
        assertTrue(legacy.origin().isEmpty());
        assertEquals(List.of(), body.diagrams());
    }

    private CommandRun prepared(String language, String body) {
        return QualifierRetirementCommandTest.prepared(this.root, language, body);
    }

    private static String block(String content, String kind) {
        return ".Diagram\n" + ("listing".equals(kind) ? "[source,text]\n----\n" + content + "\n----"
            : "....\n" + content + "\n....");
    }

    private static List<JsonNode> findings(CommandRun run, String language) {
        return CitationFormCommandTest.findings(run, language);
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }

    private Document model(String language) {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchiveIdentityCommandTest.document(language))),
            "pl".equals(language) ? Language.POLISH : Language.ENGLISH
        ).model();
    }

    @SneakyThrows
    private Place location(String token) {
        List<String> lines = Files.readString(this.root.resolve(INCLUDED)).lines().toList();
        int index = Math.toIntExact(lines.stream().takeWhile(written -> !written.contains(token)).count());
        return new Place(index + 1, lines.get(index).indexOf(token) + 1);
    }

    private static void assertCharsetLocation(JsonNode finding, String path, Place place) {
        assertEquals(path, finding.get("path").asString());
        assertEquals(place.line(), finding.get("line").asInt());
        assertEquals(place.column(), finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(CHARSET, finding.get("rule").asString());
        assertEquals(MESSAGE, finding.get("message").asString());
    }

    @SneakyThrows
    private void restored(CommandRun run, String language, String original, String ascii) {
        Path input = this.root.resolve(INCLUDED);
        String saved = Files.readString(input);
        List<JsonNode> first = findings(run, language);
        assertEquals(List.of(CHARSET), rules(first));
        Files.writeString(input, saved.replace(original, ascii));
        QualifierRetirementCommandTest.configured(run, language, ascii);
        assertEquals(List.of(), findings(run, language));
        Files.writeString(input, saved);
        QualifierRetirementCommandTest.configured(run, language, original);
        assertEquals(first, findings(run, language));
    }

    private record Place(int line, int column) {
    }
}
