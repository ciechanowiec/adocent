package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CompanyFormBoundaryTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"`ABC SKA działa.`", "[quote]\n____\nABC SKA działa.\n____",
            "[source,text]\n----\nABC SKA działa.\n----", "// ABC SKA działa.",
            "Dowód.footnote:[<<firma>>, strona 1: \"+ABC SKA działa.+\".]"}
    )
    void preservesQuotedEvidenceAndLiteralExamples(String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body));
    }

    @Test
    void preservesExactSourceTitles(@TempDir Path root) {
        String body = """
            Tytuł _ABC SKA_ pozostaje bez zmian.

            [bibliography]
            == Źródła

            . [[firma,Firma]]_ABC SKA_
            [horizontal.source-fields]
            Tytuł:: ABC SKA
            Typ:: Raport
            Nie zarchiwizowano:: książka
            """;
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body));
    }

    @Test
    @SneakyThrows
    void reportsTheOriginalIncludedFileAndWrappedCompanyForm(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "Sp.\nz o.o. działa.\n");
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new CompanyFormAbbreviation(), "ABC\ninclude::part.adoc[]"
        );
        assertEquals(1, found.size());
        assertEquals(Path.of("part.adoc"), found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startLine());
        assertEquals(2, found.getFirst().span().endLine());
    }

    @Test
    void distinguishesCompanyUsesFromAnActWithTheSameLetters(@TempDir Path root) {
        String body = "Statut archiwum (s.a.) obowiązuje. ABC s.a. działa. Przepis art. 5 s.a. określa wymóg.";
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body).size());
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body));
    }

    @Test
    void keepsAnActIntroductionFromDefiningAnUnrelatedCompanyUse(@TempDir Path root) {
        String body = "Statut koła archiwistów (SKA) obowiązuje. ABC SKA działa.";
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Sąd oddalił skargę wyrokiem z 7 sierpnia 2024 r. (III SA/Wa 1062/24).",
            "WSA w Gdańsku wydał wyrok II SA/Gd 12/20 z 3 marca 2020 r.",
            "Wyrok z 23 lutego 2016 r., sygn. III SA/Gd 912/15, jest prawomocny.",
            "Skarga dotyczyła sprawy VIII SA/Wa 5/21."}
    )
    void readsTheRepertoryOfARecognizedCaseSignatureAsNoCompany(String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body));
    }

    @Test
    void stillReportsACompanyBesideACaseSignature(@TempDir Path root) {
        String body = "Spółka ABC SA przegrała sprawę III SA/Wa 1062/24.";
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body);
        assertEquals(1, found.size(), found.toString());
        assertEquals(body.indexOf("SA ") + 1, found.getFirst().span().startColumn());
    }

    @Test
    void requiresMatchingLettersBeforeProtectingATwoLetterAcronym(@TempDir Path root) {
        String body = "Grupa autorów (SA) działa. ABC SA działa. SA (Grupa autorów) działa.";
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body).size());
    }

    /*
     * A company form opening a sentence after a footnote or an inline anchor keeps its capital, while
     * the same form inside a sentence is reported.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Umowę zawarto.footnote:[Zob. przypis.] Sp. z o.o. ABC ją podpisała.|0",
            "Umowę zawarto. [[firma]]Sp. z o.o. ABC ją podpisała.|0",
            "Umowę zawarto.footnote:[Zob. przypis.] Podpisała ją ABC Sp. z o.o. w Krakowie.|1"
        }
    )
    void readsTheOpeningAfterAFootnoteOrAnAnchor(String body, int expected, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body);
        assertEquals(expected, found.size(), body);
    }
}
