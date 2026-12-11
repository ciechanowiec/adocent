package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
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

class PolishDiagramTest {

    private static final int COMBINING_ACUTE = 0x0301;

    private static final String DRAWING = """
        = Dokument

        .Schemat płatności
        ....
        +----------+
        | Płatność |
        +----------+
        ....
        """;

    @Test
    void recognizesThePolishTitleAndAcceptsItsLabel(@TempDir Path root) {
        ParsedDocument parsed = read(root, DRAWING);
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(parsed));
        assertEquals(List.of(), new TitleLanguage().findings(parsed));
    }

    @Test
    void reportsAnEnglishPrefixWithoutSkippingTheDrawing(@TempDir Path root) {
        ParsedDocument parsed = read(root, DRAWING.replace("Schemat płatności", "Diagram of Payments"));
        assertEquals(1, parsed.facts().diagrams().size());
        assertEquals(1, new TitleLanguage().findings(parsed).size());
        assertTrue(new TitleLanguage().findings(parsed).getFirst().message().contains("Schemat"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"é", "→"})
    void rejectsUnsupportedCharactersInLabels(String character, @TempDir Path root) {
        ParsedDocument parsed = read(root, DRAWING.replace("Płatność", character));
        assertFalse(new Charset().findings(parsed).isEmpty());
    }

    @Test
    void stillReportsADamagedWallBesideAPolishLabel(@TempDir Path root) {
        ParsedDocument parsed = read(root, DRAWING.replace("| Płatność |", "ł Płatność |"));
        assertEquals(1, parsed.facts().diagrams().size());
        assertFalse(new Charset().findings(parsed).isEmpty());
        assertFalse(new BoxAlignment().findings(parsed).isEmpty());
    }

    @Test
    void acceptsPolishConnectorLabelsAndSequenceParticipants(@TempDir Path root) {
        String boxes
            = "= Diagram\n\n....\n+---+            +---+\n| A |   wysyła   | B |\n+---+----------->+---+\n....\n";
        ParsedDocument boxed = read(root, boxes);
        assertEquals(1, boxed.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(boxed));
        String sequence = "= Diagram\n\n....\nPłatnik  Odbiorca\n   |       |\n   |------>|\n   |       |\n....\n";
        ParsedDocument sequenced = read(root, sequence);
        assertEquals(1, sequenced.facts().diagrams().size());
        assertEquals(List.of(), new Charset().findings(sequenced));
    }

    @Test
    void rejectsCombiningMarksInDiagramLabels(@TempDir Path root) {
        String accent = Character.toString(COMBINING_ACUTE);
        ParsedDocument parsed = read(root, DRAWING.replace("Płatność", "o" + accent));
        assertFalse(new Charset().findings(parsed).isEmpty());
    }

    @SneakyThrows
    private static ParsedDocument read(Path root, String source) {
        Path file = root.resolve("diagram.pl.adoc");
        Files.writeString(file, source);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
    }
}
