package eu.ciechanowiec.adocent.rule.citation;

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
import org.junit.jupiter.params.provider.CsvSource;

class CitationWordingTest {

    private static final String BIBLIOGRAPHY = """

        [[sources]]
        == Źródła

        . [[record,Rekord]]_Rekord_
        [horizontal.source-fields]
        Tytuł:: Dokument
        Typ:: Raport
        Nie zarchiwizowano:: książka
        """;

    @Test
    void recognizesPolishInferencesAndKeepsQuotedOffsets(@TempDir Path root) {
        ParsedDocument parsed = read(root, "Wniosek na podstawie: <<record>>, strona 4: \"+evidence+\".");
        CitedFootnote note = new CitationReading(parsed).footnotes().getFirst();
        assertTrue(note.citation());
        assertFalse(note.direct());
        assertEquals("evidence", note.items().getFirst().quote().orElseThrow());
        assertEquals(List.of(), new CitationWording().findings(parsed));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {"Inferred from: <<record>>, page 4: \"+evidence+\".|2",
            "<<record>>, sheet Prices, wiersz 3: \"+evidence+\".|1",
            "<<record>>, arkusz Prices, komórka A1: \"+evidence+\".|0", "<<record>>, Prices!B7: \"+evidence+\".|0",
            "<<record>>, page 4.|1"}
    )
    void checksRecognizedKeywordsAndPreservesOtherFormats(String body, int count, @TempDir Path root) {
        ParsedDocument parsed = read(root, body);
        assertEquals(count, new CitationWording().findings(parsed).size());
        assertEquals(1, new CitationReading(parsed).footnotes().getFirst().items().size());
    }

    @SneakyThrows
    private static ParsedDocument read(Path root, String body) {
        Path file = root.resolve("document.pl.adoc");
        Files.writeString(file, "= Dokument\n\nTwierdzenie.footnote:[" + body + "]\n" + BIBLIOGRAPHY);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
    }
}
