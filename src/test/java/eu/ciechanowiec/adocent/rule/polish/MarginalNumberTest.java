package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

class MarginalNumberTest {

    @ParameterizedTest
    @ValueSource(strings = {"Nb 5", "Nb. 12", "nb. 123", "nb 0", "Nb[U+00A0]5", "nb.[U+2009]5", "Nb\n5"})
    void reportsEveryListedFormAndWhitespaceWithoutInventingAPage(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        List<Finding> found = findings(root, "Odsyłacz: " + text + ".");
        assertEquals(1, found.size());
        assertEquals("Odsyłacz: ".length() + 1, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().message().contains("strona N"));
        assertEquals(Optional.empty(), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== Nb 5", "* Nb. 5", "|===\n|nb. 5\n|===", ".Nb 5\n[example]\n====\nOpis.\n====",
            "Uwaga.footnote:[nb 5.]", "Uwaga.footnote:[Nb\n5.]", "*Nb 5*", "_Nb. 5_",
            "Tekst.footnote:[<<komentarz>>, art. 210, Nb 5: \"+Treść.+\".]",
            "Tekst.footnote:[<<komentarz>>, Nb.\n5: \"+Treść.+\".]"}
    )
    void checksNativeOwnersNotesAndParsedLocators(String text, @TempDir Path root) {
        assertEquals(1, findings(root, text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"strona 412", "strony 412-413", "Nb", "Nb.", "NB 5", "nB 5", "Nb pięć", "Nb5", "Nb.5",
            "ANb 5", "_Nb 5", "Nb 5a", "Nb 5_", "Nb 55A", "Nb 5[U+0301]", "a[U+0301]Nb 5",
            "Nb\n\n5", "* Nb\n* 5", "|===\n|Nb |5\n|===", "Nb `5`", "`Nb` 5",
            "Nb footnote:[5]", "[.lang-en]\nNb 5", "// Nb 5", "`Nb 5`", "\"Nb 5\"", "'Nb. 5'",
            "[U+201E]Nb 5[U+201D]", "[quote]\n____\nNb 5\n____", "[source,text]\n----\nNb 5\n----",
            "Tekst.footnote:[<<komentarz>>, strona 412: \"+Nb 5+\".]",
            "Tekst.footnote:[<<komentarz>>, rozdział 2: \"+Nb. 5+\".]"}
    )
    void preservesQuotesCodeIdentifiersAndIndependentBoundaries(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, text), text);
    }

    @Test
    void protectsSourceTitlesAndRecordMetadata(@TempDir Path root) {
        assertEquals(
            List.of(), findings(
                root, """
                    Tytuł _Nb 5_ pozostaje bez zmian.

                    [bibliography]
                    == Źródła

                    . [[komentarz,Komentarz]]_Nb 5_
                    [horizontal.source-fields]
                    Tytuł:: Nb 5
                    Typ:: Publikacja
                    Autorzy:: Jan Nowak
                    Redaktor:: Jan Nowak
                    Tom:: t. 17A
                    Nie zarchiwizowano:: egzemplarz papierowy
                    """
            )
        );
    }

    @Test
    void locatesEachItemInARepeatedSourceCitation(@TempDir Path root) {
        String body = "Tekst.footnote:[<<komentarz>>, Nb 5: \"+A.+\"; <<komentarz>>, nb. 8: \"+B.+\".]";
        List<Finding> found = findings(root, body);
        assertEquals(2, found.size());
        assertEquals(body.indexOf("Nb 5") + 1, found.getFirst().span().startColumn());
        assertEquals(body.indexOf("nb. 8") + 1, found.getLast().span().startColumn());
    }

    @Test
    @SneakyThrows
    void retainsWrappedPhysicalCoordinatesInAnIncludedOrdinaryNote(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "Uwaga.footnote:[Opis: Nb.\n12.]\n");
        List<Finding> found = findings(root, "include::part.adoc[]");
        assertEquals(1, found.size());
        Finding finding = found.getFirst();
        assertEquals(Path.of("part.adoc"), finding.span().path());
        assertEquals(1, finding.span().startLine());
        assertEquals("Uwaga.footnote:[Opis: ".length() + 1, finding.span().startColumn());
        assertEquals(2, finding.span().endLine());
        assertEquals(2, finding.span().endColumn());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new MarginalNumber(), body);
    }
}
