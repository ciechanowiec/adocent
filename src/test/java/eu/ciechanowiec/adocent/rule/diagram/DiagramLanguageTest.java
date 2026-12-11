package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DiagramLanguageTest {

    private static final int SECOND_LABEL_LINE = 12;

    private static final String BOXES = """
        +--------------------+    +---+
        | ąćęłńóśźżĄĆĘŁŃÓŚŹŻ |--->| B |
        +--------------------+    +---+
        """;

    private static final String CONNECTORS = """
        +---+            +---+
        | A |   wysyła   | B |
        +---+----------->+---+
        """;

    private static final String SEQUENCE = """
        Płatnik  Odbiorca
           |       |
           |------>|
           |       |
        """;

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {BOXES, CONNECTORS, SEQUENCE})
    void rejectsPolishTextInUnmarkedEnglishDiagrams(String drawing) {
        ParsedDocument parsed = this.read(literal(drawing), Language.ENGLISH);
        assertEquals(1, parsed.facts().diagrams().size());
        List<Finding> findings = new Charset().findings(parsed);
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains("English diagram"));
    }

    @ParameterizedTest
    @ValueSource(strings = {BOXES, CONNECTORS, SEQUENCE})
    void acceptsPolishTextInUnmarkedPolishDiagrams(String drawing) {
        ParsedDocument parsed = this.read(literal(drawing), Language.POLISH);
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(parsed));
    }

    @ParameterizedTest
    @ValueSource(strings = {BOXES, CONNECTORS, SEQUENCE})
    void acceptsPolishTextInMarkedEnglishDocumentBlocks(String drawing) {
        ParsedDocument parsed = this.read("[.lang-pl]\n" + literal(drawing), Language.ENGLISH);
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(parsed));
    }

    @Test
    void acceptsThePolishRoleOnAListingBlock() {
        ParsedDocument parsed = this.read("[listing.lang-pl]\n----\n" + BOXES + "----\n", Language.ENGLISH);
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(parsed));
    }

    @Test
    void inheritsThePolishRoleFromAnEnclosingBlock() {
        ParsedDocument parsed = this.read("[.lang-pl]\n--\n" + literal(BOXES) + "--\n", Language.ENGLISH);
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(parsed));
    }

    @Test
    void givesTheNearestEnglishRolePrecedenceOverPolishContext() {
        ParsedDocument parsed = this.read(
            "[.lang-pl]\n--\n[.lang-en]\n" + literal(BOXES) + "--\n", Language.POLISH
        );
        assertEquals(1, parsed.facts().diagrams().size());
        List<Finding> findings = new Charset().findings(parsed);
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains("English diagram"));
    }

    @Test
    void confinesThePolishRoleToItsBlock() {
        ParsedDocument parsed = this.read(
            "[.lang-pl]\n" + literal(BOXES) + "\n" + literal(BOXES), Language.ENGLISH
        );
        assertEquals(2, parsed.facts().diagrams().size());
        List<Finding> findings = new Charset().findings(parsed);
        assertEquals(1, findings.size());
        assertEquals(SECOND_LABEL_LINE, findings.getFirst().span().startLine());
    }

    @Test
    @SneakyThrows
    void keepsTheLanguageOfEachRepeatedIncludeOccurrence() {
        Path included = this.root.resolve("shared.adoc");
        Files.writeString(included, literal(BOXES));
        ParsedDocument parsed = this.read(
            """
                [.lang-pl]
                --
                include::shared.adoc[]
                --

                [.lang-en]
                --
                include::shared.adoc[]
                --
                """, Language.ENGLISH
        );
        assertEquals(
            List.of(Language.POLISH, Language.ENGLISH), new Diagrams(parsed).all().stream()
                .map(DiagramBlock::language).toList()
        );
        List<Finding> findings = new Charset().findings(parsed);
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(Path.of("shared.adoc"), findings.getFirst().span().path());
    }

    @ParameterizedTest
    @ValueSource(strings = {"é", "→"})
    void keepsOtherNonAsciiCharactersForbiddenInMarkedPolishBlocks(String character) {
        ParsedDocument parsed = this.read(
            "[.lang-pl]\n" + literal(BOXES.replace("ą", character)), Language.ENGLISH
        );
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(1, new Charset().findings(parsed).size());
    }

    @Test
    void wordsAFindingInTheLanguageOfTheDrawing() {
        String unlabeled = "+---+    +---+\n| A |--->|   |\n+---+    +---+\n";
        ParsedDocument parsed = this.read(literal(unlabeled) + "\n[.lang-en]\n" + literal(unlabeled), Language.POLISH);
        assertEquals(
            List.of(
                "Ramka nie ma etykiety; nazwij element wewnątrz jej obrysu",
                "Box has no label; name the element inside its outline"
            ),
            new ElementLabels().findings(parsed).stream().map(Finding::message).toList()
        );
    }

    private static String literal(String drawing) {
        return "....\n" + drawing + "....\n";
    }

    @SneakyThrows
    private ParsedDocument read(String content, Language language) {
        Path file = this.root.resolve("drawing.adoc");
        Files.writeString(file, "= Drawing\n\n" + content);
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
