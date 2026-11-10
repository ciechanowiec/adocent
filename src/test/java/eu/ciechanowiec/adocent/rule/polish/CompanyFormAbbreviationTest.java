package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.notation.CompanyForm;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class CompanyFormAbbreviationTest {

    @ParameterizedTest
    @MethodSource("forms")
    void correctsEveryCataloguedVariantAfterACompanyName(CompanyForm form, @TempDir Path root) {
        for (String rejected : form.rejected()) {
            List<Finding> found = findings(root, "ABC " + rejected + " działa.");
            assertEquals(1, found.size(), rejected + found);
            assertEquals(Optional.of(form.abbreviation()), found.getFirst().replacement());
            assertTrue(found.getFirst().message().contains(form.basis()));
            assertEquals(5, found.getFirst().span().startColumn());
        }
    }

    @ParameterizedTest
    @MethodSource("forms")
    void acceptsEveryStatutorySpellingWithoutNeedingCompanyContext(CompanyForm form, @TempDir Path root) {
        assertEquals(List.of(), findings(root, form.abbreviation() + " działa."));
        assertEquals(List.of(), findings(root, "ABC " + form.abbreviation() + " działa."));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Sp. z o.o. działa.|0
            To firma. Sp. z o.o. działa.|0
            == Sp. z o.o.|0
            * Sp. z o.o. działa.|0
            Spółka z o.o. działa.|0
            Sp.j. działa.|1
            Sp. p. działa.|1
            Sp. z o. o. działa.|1
            ABC Sp. z o.o. działa.|1
            ABC sp.j. działa.|1
            """
    )
    void preservesOpeningCapitalsWithoutAcceptingOtherSpellingChanges(String body, int expected, @TempDir Path root) {
        assertEquals(expected, findings(root, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"spółka Alfa SA działa.", "Spółka Alfa SA działa.", "Zarząd spółki Alfa PSA działa.",
            "W spółce Alfa SKA działa zarząd.",
            "ABC\nSKA działa.", "ABC[U+00A0]SKA działa.", "ABC[U+202F]SKA działa.",
            "ABC Sp.\nz o.o. działa.", "Uwaga.footnote:[ABC SKA działa.]", "== ABC SKA", "* ABC SKA działa.",
            "|===\n|ABC SKA\n|===", ".ABC SKA\n|===\n|Nazwa\n|===", "ABC SA."}
    )
    void checksNativeProseOwnersAndOrdinaryNotes(@ConvertWith(CodePointText.class) String body, @TempDir Path root) {
        assertEquals(1, findings(root, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Badanie PSA potwierdza wynik.", "Wyrok SA kończy sprawę.", "== Badanie PSA", "== Wyrok SA",
            ".Badanie PSA\n|===\n|Wynik\n|===", "Poziom PSA wzrósł.", "PSA wzrósł.", "SA orzekł.",
            "Dźwięk ska jest popularny.", "Alfa SA działa.", "ABC\n\nSKA działa.", "* ABC\n* SKA działa.",
            "|===\n|ABC |SKA\n|===", "ABC `nazwa` SKA działa.", "ABCSKA działa.", "ABC SKALA działa.",
            "ABC xsp.j. działa.", "ABC sp.j.inna działa.",
            "Polskie Stowarzyszenie Archiwistów (PSA) działa. ODDZIAŁ PSA działa.",
            "Polskie Stowarzyszenie Archiwistów (PSA) działa. ODDZIAŁ p.s.a. działa.",
            "Polskie Stowarzyszenie Archiwistów (PSA) działa. ODDZIAŁ P.[U+00A0]S. A. działa.",
            "Stowarzyszenie Archiwistów (SA) działa. ODDZIAŁ SA działa.",
            "SA (Stowarzyszenie Archiwistów) działa. ODDZIAŁ SA działa.",
            "Stowarzyszenie Konserwatorów Archiwów (SKA) działa. ODDZIAŁ SKA działa.",
            "Uwaga.footnote:[Polskie Stowarzyszenie Archiwistów (PSA) działa. ODDZIAŁ PSA działa.]",
            "Statut praw jawnych (s.p.j.) obowiązuje. Przepis art. 5 s.p.j. określa wymóg.",
            "Statut archiwum (s.a.) obowiązuje. Przepis art. 5 s.a. określa wymóg.",
            "Prawo składów archiwalnych (p.s.a.) obowiązuje. Przepis art. 5 p.s.a. określa wymóg."}
    )
    void leavesUnrelatedAcronymsActReferencesAndUncertainContextsAlone(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, body), body);
    }

    private static List<CompanyForm> forms() {
        return PolishLegalNotation.companyForms();
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new CompanyFormAbbreviation(), body);
    }
}
