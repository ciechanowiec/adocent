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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PromulgationReferenceTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"Dz.U. z 2024 r. poz. 18", "dz.u. 2024 poz. 18", "Dz.U. 2024 poz. 18", "Dz. U. z 2024r. poz.18",
            "Dz. U. z 2012 r. Nr 1, poz. 1", "M.P. z 2023 r. poz. 100", "M. P. z 2012 r. Nr 1, poz. 1",
            "Dz.Urz. Woj. Mazowieckiego z 2026 r. poz. 1", "Dz.Urz. UE L 169 z 30.06.2017, s. 46",
            "Dz. Urz. UE L 169 z 31 czerwca 2017 r., s. 46", "Dz. Urz. UE L 169 z 30 czerwca 2017 r.",
            "Dz. Urz. UE L 2024/1689 z 12 lipca 2024 r.", "Dz. Urz. UE C, 2025/4390 z 9 września 2025 r.",
            "Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r., s. 1",
            "Dz. Urz. UE L, 2024/1689 z 30 lutego 2024 r.", "ze zm.", "z późn. zm.", "t.j.", "tekst jedn.",
            "Dz.U.", "T.J.", "Z PÓŹN. ZM."}
    )
    void reportsEachRecognizedNotationDefectOnce(String text, @TempDir Path root) {
        List<Finding> found = findings(root, "Publikacja: " + text + ".");
        assertEquals(1, found.size(), found.toString());
        assertEquals("Publikacja: ".length() + 1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Dz. U. z 2024 r. poz. 18", "Dz. U. z 2000 r. Nr 94, poz. 1037",
            "Dz. U. z 2011 r. Nr 1, poz. 1", "Dz. U. z 2012 r. poz. 1", "M. P. z 2023 r. poz. 100",
            "M. P. z 2011 r. Nr 1, poz. 1", "Dz. Urz. Woj. Maz. z 2026 r. poz. 1", "Dz. Urz. MS z 2026 r. poz. 1",
            "Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46", "Dz. Urz. UE C 1 z 29 lutego 2024 r., s. 1",
            "Dz. Urz. UE L, 2024/1967 z 15 lipca 2024 r.", "Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.",
            "Dz. U.\nz 2024 r. poz. 18", "Dz.[U+00A0]U. z 2024 r. poz. 18", "To tekst jednolity.",
            "Pozostają zmiany.", "M. P. to inicjały.", "at.j.example", "tekst jedn.oraz"}
    )
    void acceptsCanonicalDatesHistoricalBoundariesAndOrdinaryWording(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, text));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== Dz.U. 2024 poz. 18", "* Dz.U. 2024 poz. 18", "|===\n|Dz.U. 2024 poz. 18\n|===",
            "Uwaga.footnote:[Dz.U. 2024 poz. 18.]", "Uwaga.footnote:[Tekst\njedn. opisano.]",
            "*Dz.U. 2024 poz. 18*", "_Dz.U. 2024 poz. 18_",
            "Tekst.footnote:[<<akt>>, Dz.U. 2024 poz. 18: \"+Treść.+\".]",
            "Tekst.footnote:[<<akt>>, t.j.: \"+Treść.+\".]"}
    )
    void checksIndependentOwnersOrdinaryNotesAndCitationLocators(String text, @TempDir Path root) {
        assertEquals(1, findings(root, text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"\"t.j. Dz.U. 2024 poz. 18 ze zm.\"", "[U+201E]t.j. Dz.U. 2024 poz. 18[U+201D]",
            "`Dz.U. 2024 poz. 18`", "[source,text]\n----\nDz.U. 2024 poz. 18\n----",
            "[quote]\n____\nDz.U. 2024 poz. 18\n____", "// Dz.U. 2024 poz. 18",
            "Tekst.footnote:[<<akt>>, strona 1: \"+t.j. Dz.U. 2024 poz. 18 ze zm.+\".]",
            "Dz. U. z\n\n2024 r. poz.18", "* Dz. U. z\n* 2024 r. poz.18",
            "|===\n|Dz. U. z |2024 r. poz.18\n|===", "Dz. U. z `2024` r. poz.18",
            "Dz. U. z footnote:[2024] r. poz.18", "[.lang-en]\nDz.U. 2024 poz. 18."}
    )
    void protectsQuotesCodeForeignWordingAndIndependentOwnerBoundaries(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, text), text);
    }

    @Test
    void keepsSourceFieldsAndExactTitlesOutsideAuthoredNotation(@TempDir Path root) {
        assertEquals(
            List.of(), findings(
                root, """
                    Tytuł _t.j. Dz.U. 2024 poz. 18 ze zm._ pozostaje bez zmian.

                    [bibliography]
                    == Źródła

                    . [[akt,Akt]]_t.j. Dz.U. 2024 poz. 18 ze zm._
                    [horizontal.source-fields]
                    Tytuł:: t.j. Dz.U. 2024 poz. 18 ze zm.
                    Typ:: Raport
                    Nie zarchiwizowano:: książka
                    """
            )
        );
    }

    @Test
    void namesTheSourceRecordRepairAndOnlyOffersALiteralSpacingReplacement(@TempDir Path root) {
        List<Finding> found = findings(root, "t.j. Dz.U. 2024 poz. 18 ze zm.");
        assertEquals(3, found.size());
        assertTrue(found.stream().anyMatch(finding -> finding.message().contains("Zmiany po tekście jednolitym")));
        assertEquals(1, found.stream().filter(finding -> finding.replacement().isPresent()).count());
        assertEquals(Optional.of("Dz. U."), findings(root, "Dz.U.").getFirst().replacement());
    }

    @Test
    @SneakyThrows
    void carriesWrappedIncludedAddressesToTheirPhysicalSource(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "Dz. U. z\n2024r. poz.18\n");
        List<Finding> found = findings(root, "Publikacja:\ninclude::part.adoc[]");
        assertEquals(1, found.size());
        assertEquals(Path.of("part.adoc"), found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startLine());
        assertEquals(2, found.getFirst().span().endLine());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Dz.U. L, 2024/1967, 15.7.2024|Dz. Urz. UE L, 2024/1967 z 15 lipca 2024 r.
            Dz.U C, C/2025/4390, 9.9.2025|Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.
            Dz.U. C, C/2025/4390, 9.9.2025|Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.
            Dz.U. 2024 poz. 18|Dz. U. z 2024 r. poz. 18
            dz.u. z 2024r. poz.18|Dz. U. z 2024 r. poz. 18
            Dz.U. z 2000 r. Nr94,poz.1037|Dz. U. z 2000 r. Nr 94, poz. 1037
            M.P. 2023 poz.100|M. P. z 2023 r. poz. 100
            Dz.Urz. UE L 169 z 30.06.2017, s. 46|Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46
            Dz.Urz. UE L 2024/1967 z 15 lipca 2024 r.|Dz. Urz. UE L, 2024/1967 z 15 lipca 2024 r.
            Dz.Urz. UE C C/2025/4390 z 9 września 2025 r.|Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.
            Dz.Urz. Woj. Mazowieckiego 2026 poz.1|Dz. Urz. Woj. Maz. z 2026 r. poz. 1
            Dz.Urz. MS 2026 poz.1|Dz. Urz. MS z 2026 r. poz. 1
            """
    )
    void proposesTheExactAddressWithoutChangingItsIdentifiers(String written, String expected, @TempDir Path root) {
        assertEquals(Optional.of(expected), findings(root, written).getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Dz. U. z 2012 r. Nr 94, poz. 1037", "Dz. Urz. UE L 169 z 30 czerwca 2017 r.",
            "Dz. Urz. UE L 169 z 31 czerwca 2017 r., s. 46", "Dz. Urz. UE C, 2025/4390 z 9 września 2025 r.",
            "Dz. Urz. UE L 169 z 03/04/2017, s. 46"}
    )
    void asksForMissingOrAmbiguousInformationWithoutInventingIt(String written, @TempDir Path root) {
        assertEquals(Optional.empty(), findings(root, written).getFirst().replacement());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Dz. Urz. Woj. Pomorskiego z 2018 r. poz. 102|Dz. Urz. Woj. Pom. z 2018 r. poz. 102
            Dz. Urz. Województwa Kujawsko-Pomorskiego z 2019 r. poz. 7|Dz. Urz. Woj. Kuj.-Pom. z 2019 r. poz. 7
            Dz. Urz. Woj. Wielkopolskiego z 2019 r. poz. 5|Dz. Urz. Woj. Wlkp. z 2019 r. poz. 5
            Dz. Urz. Woj. Śl. z 2020 r. poz. 3|Dz. Urz. Woj. Śląskiego z 2020 r. poz. 3
            Dz. Urz. Woj. Lodzkiego z 2020 r. poz. 4|Dz. Urz. Woj. Łódzkiego z 2020 r. poz. 4
            Dz.Urz.Woj.Lubus. 2021 poz. 9|Dz. Urz. Woj. Lubuskiego z 2021 r. poz. 9
            Dz. Urz. Woj. Warm. - Maz. z 2022 r. poz. 11|Dz. Urz. Woj. Warmińsko-Mazurskiego z 2022 r. poz. 11
            Dz. Urz. Woj. Pom. z 2018 r. pod poz. 102|Dz. Urz. Woj. Pom. z 2018 r. poz. 102
            """
    )
    void namesTheSingleAbbreviationOfAVoivodeshipJournal(String written, String expected, @TempDir Path root) {
        List<Finding> found = findings(root, written);
        assertEquals(1, found.size(), found.toString());
        assertEquals(Optional.of(expected), found.getFirst().replacement());
        assertEquals("Zapisz adres dziennika jako '" + expected + "'.", found.getFirst().message());
    }

    @Test
    void namesTheVoivodeshipFormWhenTheYearIsMissing(@TempDir Path root) {
        List<Finding> found = findings(root, "Zmianę ogłoszono (Dz. Urz. Woj. Pomorskiego poz. 2547).");
        assertEquals(1, found.size(), found.toString());
        assertEquals(Optional.empty(), found.getFirst().replacement());
        assertEquals(
            "Zapisz adres dziennika w postaci 'Dz. Urz. Woj. Pom. z YYYY r. poz. N'.", found.getFirst().message()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Dz. U. z 2012 r. Nr 1, poz. 1|Zapisz adres dziennika w jednej z postaci: 'Dz. U. z YYYY r. poz. N', \
            'Dz. U. z YYYY r. Nr N, poz. N'. Oznaczenie 'Nr' podawaj tylko dla lat przed 2012.
            M. P. z 2015 r. Nr 1, poz. 1|Zapisz adres dziennika w jednej z postaci: 'M. P. z YYYY r. poz. N', \
            'M. P. z YYYY r. Nr N, poz. N'. Oznaczenie 'Nr' podawaj tylko dla lat przed 2012.
            Dz.U. 2024 poz. 18|Zapisz adres dziennika jako 'Dz. U. z 2024 r. poz. 18'.
            Dz.Urz. Woj. Mazowieckiego z 2026 r. poz. 1|Zapisz adres dziennika jako \
            'Dz. Urz. Woj. Maz. z 2026 r. poz. 1'.
            """
    )
    void namesTheIssueNumberRuleOnlyForAnIssueWrittenFrom2012(String written, String message, @TempDir Path root) {
        assertEquals(
            List.of(message), findings(root, "Publikacja: " + written + ".").stream().map(Finding::message).toList()
        );
    }

    @Test
    void wordsTheJournalFindingInTheLanguageOfTheCheckedText(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.ENGLISH).checked(
            new PromulgationReference(), "Publication: Dz. U. z 2012 r. Nr 1, poz. 1."
        );
        assertEquals(
            List.of(
                "Write the journal address in one of the forms 'Dz. U. z YYYY r. poz. N', "
                    + "'Dz. U. z YYYY r. Nr N, poz. N'. Write 'Nr' only for years before 2012."
            ), found.stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Dz. Urz. Woj. Pod. z 2020 r. poz. 8", "Dz. Urz. Woj. Xyz. z 2020 r. poz. 8",
            "Dz. Urz. Woj. Lub z 2020 r. poz. 8"}
    )
    void listsTheVoivodeshipAbbreviationsForAnUnclearIssuer(String written, @TempDir Path root) {
        List<Finding> found = findings(root, written);
        assertEquals(Optional.empty(), found.getFirst().replacement());
        assertTrue(found.getFirst().message().contains("Dz. Urz. Woj. Podlaskiego z YYYY r. poz. N"), found.toString());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new PromulgationReference(), body);
    }
}
