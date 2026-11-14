package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The Polish convention owns signature defects without changing source evidence.
 */
class CaseCitationTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Sąd w uchwale z 7 marca 2019 r. (III CZP 74/18) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (I ACa 456/20) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (III CZ 1/20) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (MMMM CZP 1/20) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (III Cz 1/20) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (II SA/Wa 123/19) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (C-106/16) przyjął wykładnię.",
            "Sąd w wyroku z 13 października 2021 r. (T-646/16 P-RENV-RX) przyjął wykładnię.",
            "Sąd w wyroku z 13 października 2021 r. (T-646/16 P RENV-RX) przyjął wykładnię.",
            "Sąd w wyroku z 7.03.2019 r. (III CZP 74/18) przyjął wykładnię.",
            "Sąd w uchwale z 7 marca 2019 r.\n(III CZP 74/18) przyjął wykładnię.",
            "Sąd w uchwale z 7 marca 2019 r. (III\nCZP 74/18) przyjął wykładnię.",
            "Sąd w uchwale z 7[U+00A0]marca 2019 r. (III CZP 74/18) przyjął wykładnię.",
            "Przykład `III czp 74` zachowuje zapis.",
            "Opis nie zawiera sygnatury."
        }
    )
    void acceptsCompleteCitationsAndLeavesNumericDatesToTheirRule(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new CaseCitation(), body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Sąd w uchwale z 7 marca 2019 r., III CZP 74/18, przyjął wykładnię.",
            "Sąd w uchwale (sygn. akt III CZP 74/18) przyjął wykładnię.",
            "Sąd w uchwale z 7 marca 2019 r. (III czp 74/18) przyjął wykładnię.",
            "Sąd w uchwale z 7 marca 2019 r. (III CZP 74) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (I ACA 456/20) przyjął wykładnię.",
            "Sąd w wyroku z 13 października 2021 r. (T-646/16 p-renv-rx) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (II SA/WA 123/19) przyjął wykładnię.",
            "Sąd w wyroku (C-106/16) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (C-106) przyjął wykładnię.",
            "Sąd w wyroku z marca 2019 r. (C-106/16) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (C-106/16, Polbud) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. (sygn. akt C-106/16) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r.\n\n(C-106/16) przyjął wykładnię.",
            "Sąd w wyroku z 7 marca 2019 r. `tekst` (C-106/16) przyjął wykładnię.",
            "Opis.footnote:[Sąd przyjął wykładnię w uchwale (III CZP 74/18).]",
            "Opis.footnote:[Sąd orzekł z 7.03.2019 r. (III CZP 74/18).]"
        }
    )
    void reportsAnAuthoredConventionDefectInItsOwnProseOwner(String body, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new CaseCitation(), body);
        assertEquals(1, found.size(), found.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"IIII CZP 1/20", "IIV C 1/20", "WA.IIII NS-REJ.KRS/12/25/001", "T-12/25 Int IIV"})
    void reportsMalformedRomanComponentsWithoutGuessingTheirValues(String signature, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new CaseCitation(),
            "Sąd orzekł z 7 marca 2019 r. (" + signature + ")."
        );
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("błędną liczbę rzymską"));
        assertTrue(found.getFirst().replacement().isEmpty());
    }

    @Test
    void reportsAmbiguousCaseWithoutInventingAReplacement(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new CaseCitation(),
            "Sąd orzekł z 7 marca 2019 r. (III cz 1/20)."
        );
        assertEquals(1, found.size());
        assertTrue(found.getFirst().replacement().isEmpty());
        assertTrue(found.getFirst().message().contains("dokładną sygnaturę z orzeczenia"));
    }

    @Test
    void preservesQuotedEvidenceTitlesAndItalicizedRecordedCaseNames(@TempDir Path root) {
        String body = """
            [quote]
            ____
            Sąd orzekł (III czp 74).
            ____

            Cytat.footnote:[<<record>>, strona 1: "+Sąd orzekł (III czp 74).+".]

            Tytuł _Orzeczenie (III czp 74)_ zachowuje zapis. Sprawa _Polbud_ dotyczy spółki.

            [bibliography]
            == Źródła

            . [[record,Orzeczenie]]_Orzeczenie_
            [horizontal.source-fields]
            Tytuł:: Orzeczenie (III czp 74)
            Typ:: Orzeczenie sądu Unii Europejskiej
            Nazwa sprawy:: Polbud
            Nie zarchiwizowano:: papier
            """;
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new CaseCitation(), body));
        List<Finding> bare = new LanguageText(root, Language.POLISH).checked(
            new CaseCitation(), body.replace("Sprawa _Polbud_", "Sprawa Polbud")
        );
        assertEquals(1, bare.size());
        assertEquals("_Polbud_", bare.getFirst().replacement().orElseThrow());
    }

    @Test
    void checksCitationLocatorsAndRetainsTheirOriginalColumn(@TempDir Path root) {
        String body = """
            Opis.footnote:[<<record>>, III CZP 74/18: "+Treść źródła.+".]

            [bibliography]
            == Źródła

            . [[record,Orzeczenie]]_Orzeczenie_
            [horizontal.source-fields]
            Tytuł:: Orzeczenie
            Typ:: Raport
            Nie zarchiwizowano:: papier
            """;
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new CaseCitation(), body);
        assertEquals(1, found.size(), found.toString());
        assertEquals(body.indexOf("III") + 1, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().message().contains("w nawiasie"));
        List<Finding> numeric = new LanguageText(root, Language.POLISH).checked(
            new CaseCitation(),
            body.replace("III CZP 74/18", "z 7.03.2019 r. (III CZP 74/18)")
        );
        assertEquals(1, numeric.size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Sąd w uchwale z 7 marca 2019 r. (`III CZP 74/18`) przyjął wykładnię.|III CZP 74/18|34
            Sąd orzekł w sprawie `+II SA/Wa 123/19+`.|II SA/Wa 123/19|22
            Sygnatura ``I ACa 456/20`` wskazuje sprawę.|I ACa 456/20|11
            Sprawa `III czp 74/18` dotyczy najmu.|III CZP 74/18|8
            Sąd tak orzekł.footnote:[Zob. `C-106/16`.]|C-106/16|31
            Trybunał orzekł w sprawie `P 14/10`.|P 14/10|27
            == Uchwała `III CZP 74/18`|III CZP 74/18|12
            """
    )
    void reportsAMonospacedSignatureWithItsPlainForm(String body, String plain, int column, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new CaseCitation(), body);
        String message = "Zapisz sygnaturę '%s' zwykłym tekstem, bez czcionki o stałej szerokości".formatted(plain);
        assertEquals(List.of(message), found.stream().map(Finding::message).toList(), body);
        assertEquals(Optional.of(plain), found.getFirst().replacement());
        assertEquals(column, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Instrukcja pokazuje zapis `z 7 marca 2019 r. (III CZP 74/18)` jako przykład.",
            "Kod `III CZP 74/18x` nie jest sygnaturą.",
            "Pole `CZP` nie zawiera numeru sprawy.",
            "Wersja `v74/18` jest stabilna.",
            "[source,text]\n----\nSąd w uchwale z 7 marca 2019 r. (`III CZP 74/18`) przyjął wykładnię.\n----",
            "[quote]\n____\nSąd w uchwale z 7 marca 2019 r. (`III CZP 74/18`) przyjął wykładnię.\n____",
            "// Sąd w uchwale z 7 marca 2019 r. (`III CZP 74/18`) przyjął wykładnię."
        }
    )
    void leavesExamplesOtherCodeAndProtectedBlocksAlone(String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new CaseCitation(), body), body);
    }
}
