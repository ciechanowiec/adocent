package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

class ActAbbreviationTest {

    @ParameterizedTest
    @ValueSource(strings = {"k.s.h.", "k.c.", "k.p.c.", "p.u.", "u.f.r.", "ż.ź."})
    void requiresEveryDottedActAbbreviationToBeIntroduced(String abbreviation, @TempDir Path root) {
        List<Finding> findings = findings(root, "Przepis art. 5 " + abbreviation + " reguluje umowę.");
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains("bezpośrednio po pełnym tytule aktu"));
        assertTrue(findings.getFirst().replacement().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kodeks spółek handlowych (k.s.h.) reguluje spółki. Przepis art. 5 k.s.h. określa wyjątek.",
            "Ustawa z 15 września 2000 r. - Kodeks spółek handlowych (k.s.h.) reguluje spółki.",
            "Ustawa z 26 stycznia 2023 r. o fundacji rodzinnej (u.f.r.) reguluje fundacje.",
            "Przepis wynika z ustawy z dnia 26 stycznia 2023 r. o fundacji rodzinnej (u.f.r.).",
            "Przepis wynika z ustawy o fundacji rodzinnej (u.f.r.).",
            "Przepis wynika z Kodeksu cywilnego (k.c.).",
            "Przepis wynika z Prawa upadłościowego (p.u.).",
            "Ustawa z 29 sierpnia 1997 r. - Ordynacja podatkowa (o.p.) określa procedurę.",
            "Uchwała Sejmu w sprawie kontroli (u.s.k.) określa zasady.",
            "Regulamin Sejmu (r.s.) określa procedurę.",
            "Ordynacja podatkowa (o.p.) określa procedurę.",
            "Traktat o funkcjonowaniu Unii Europejskiej (t.f.u.e.) określa zasady.",
            "Karta praw podstawowych (k.p.p.) określa zasady.",
            "Ustawa z 30 sierpnia 2002 r. - Prawo o postępowaniu przed sądami administracyjnymi (p.p.s.a.) "
                + "obowiązuje.",
            "Ustawa z 10 maja 2018 r. o ochronie danych osobowych (u.o.d.o.) obowiązuje.",
            "Ustawa o przeciwdziałaniu praniu pieniędzy (u.p.p.p.) obowiązuje.",
            "Rozporządzenie Ministra Finansów z 2 maja 2020 r. w sprawie kontroli (r.s.k.) określa procedurę.",
            "Rozporządzenie w sprawie kontroli (r.s.k.) określa procedurę. Przepis § 1 ust. 2 r.s.k. określa wyjątek.",
            "Uchwała Rady Ministrów nr 12 z 2 maja 2020 r. w sprawie kontroli (u.s.k.) określa procedurę.",
            "Dyrektywa Parlamentu Europejskiego i Rady (UE) 2017/1132 z 14 czerwca 2017 r. "
                + "w sprawie spółek (d.s.s.) określa zasady.",
            "Kodeks spółek\nhandlowych (k.s.h.) reguluje spółki.",
            "_Kodeks spółek handlowych_ (k.s.h.) reguluje spółki.",
            "Kodeks cywilny (k.c.).\n\n== Umowy\n\nPrzepis art. 5 k.c. określa wyjątek."
        }
    )
    void acceptsTitlesInflectionsAndExcludedDateIssuerAndNumberClauses(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kodeks spółek handlowych (KSH).", "Kodeks spółek handlowych (ksh).",
            "Kodeks spółek handlowych (K.S.H.).", "Kodeks spółek handlowych (k.s.h).",
            "Przepis art. 5 KSH określa wyjątek.", "Przepis art. 5 ksh określa wyjątek."
        }
    )
    void repairsCaseAndPeriodsWithoutGuessingTheFullTitle(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("Napisz 'k.s.h.'"), found.toString());
        assertFalse(found.getFirst().message().contains("Kodeks"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"(dalej: u.f.r.)", "(dalej jako: u.f.r.)", "(dalej \"u.f.r.\")",
            "(dalej [U+201E]u.f.r.[U+201D])", ", zwana dalej u.f.r.,", ", zwaną dalej u.f.r.,"}
    )
    void requiresDirectParenthesesInsteadOfDalej(
        @ConvertWith(CodePointText.class) String introduction, @TempDir Path root
    ) {
        List<Finding> found = findings(root, "Ustawa o fundacji rodzinnej " + introduction + " reguluje fundacje.");
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("Napisz '(u.f.r.)'"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ustawa o fundacji rodzinnej (u.p.r.).", "Kodeks spółek handlowych (k.c.).",
            "Ustawa z 26 stycznia 2023 r. o fundacji rodzinnej (u.z.f.r.).",
            "Rozporządzenie Ministra Finansów w sprawie kontroli (r.m.f.s.k.).",
            "Ustawa - Prawo o postępowaniu przed sądami administracyjnymi (p.s.a.)."
        }
    )
    void requiresTheLettersToMatchTheTitleTheAuthorActuallySupplied(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("nie odpowiadają podanemu pełnemu tytułowi"), found.toString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Prawo jest ważne. Decyzja jest ostateczna. Ustawa obowiązuje.",
            "Prawo do odpoczynku przysługuje pracownikowi.",
            "Spółki ABC S.A., DEF S.K.A., GHI P.S.A. i JKL sp. z o.o. działają.",
            "ABC spółka z o.o. oraz DEF sp.p., GHI sp.k. i JKL sp. j. działają.",
            "Publikator to Dz. U. z 2024 r. poz. 18 oraz M. P. z 2024 r. poz. 20.",
            "Ustawa o fundacji rodzinnej (art. 5) reguluje fundacje.",
            "Ustawa o fundacji rodzinnej (zob. niżej) reguluje fundacje.",
            "Przykład `k.s.h.` zachowuje zapis."
        }
    )
    void preservesOrdinaryWordsAndOtherLegalNotation(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Szczyt wznosi się na 3340 m n.p.m.", "Schronisko leży ok. 1 250 m n.p.m. na grani.",
            "Erupcja nastąpiła ok. 1450 r. p.n.e.", "Jezioro powstało ok. 10900 p.n.e.",
            "Sofiści (V i IV wiek p.n.e.) badali język.", "Miasto założono w VI w. p.n.e.",
            "Szczepienie do ukończenia 14 r.ż. jest bezpłatne.", "Osoby powyżej 18 r.ż. płacą."
        }
    )
    void readsHeightEraAndAgeNotationAsOrdinaryAbbreviations(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis art. 5 n.p.m. określa wyjątek.", "Przepis art. 1450 p.n.e. określa wyjątek.",
            "Przepis art. 18 r.ż. określa wyjątek.", "Przepis § 3 ust. 14 r.ż. określa wyjątek."
        }
    )
    void stillReadsTheSameLettersAfterAStatutoryUnitAsAnAct(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Przed użyciem wprowadź '"), found.toString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Skrót n.p.m. oznacza wysokość.", "Szczyt ma 3340 n.p.m. wysokości.", "Okres p.n.e. był długi.",
            "Wiek r.ż. jest podany.", "Skrót k.c. po 1450 r. określa wyjątek."
        }
    )
    void requiresTheQuantityDirectlyBeforeTheOrdinaryAbbreviation(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Przed użyciem wprowadź '"), found.toString());
    }

    @Test
    void anExplicitActIntroductionKeepsPrecedenceOverTheQuantity(@TempDir Path root) {
        List<Finding> found = findings(
            root, "Złoże powstało w 1450 r. p.n.e. Prawo nadzoru energetycznego (p.n.e.) określa zasady."
        );
        assertEquals(1, found.size(), found.toString());
        assertEquals("Złoże powstało w 1450 r. ".length() + 1, found.getFirst().span().startColumn());
    }

    @Test
    void doesNotExemptCompanyLettersOutsideTheirCompanyForm(@TempDir Path root) {
        assertEquals(1, findings(root, "Przepis art. 5 o.o. określa wyjątek.").size());
    }

    @Test
    void requiresAnIntroductionForAParagraphReferenceWithoutSuggestingAnActTitle(@TempDir Path root) {
        List<Finding> found = findings(root, "Przepis § 1 ust. 2 r.s.k. określa wyjątek.");
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("bezpośrednio po pełnym tytule aktu"));
        assertTrue(found.getFirst().replacement().isEmpty());
        assertFalse(found.getFirst().message().contains("Rozporządzenie"));
    }

    @Test
    void rejectsRepeatedIntroductionsAndNamesTheirOriginalLine(@TempDir Path root) {
        List<Finding> found = findings(root, "Kodeks cywilny (k.c.).\n\n== Umowy\n\nKodeks cywilny (k.c.).");
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("wprowadzono już w wierszu 3"));
    }

    @Test
    void trueRequiresANewIntroductionInEachSection(@TempDir Path root) {
        String body = "Kodeks cywilny (k.c.).\n\n== Umowy\n\nPrzepis art. 5 k.c. określa wyjątek.";
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(true), body);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("w innej sekcji"));
    }

    @Test
    void trueRejectsASecondIntroductionInTheSameSection(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new ActAbbreviation(true), "Kodeks cywilny (k.c.) obowiązuje.\n\nPotem Kodeks cywilny (k.c.) zmieniono."
        );
        assertEquals(1, found.size());
        assertEquals("Skrót 'k.c.' wprowadzono już w wierszu 3; używaj samego skrótu", found.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void reportsTheFullTitleWrittenAgainInAnyCase(boolean each, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new ActAbbreviation(each), "Ustawa z 23 kwietnia 1964 r. - Kodeks cywilny (k.c.) reguluje umowy. "
                + "Strony stosują ustawę z 23 kwietnia 1964 r. - Kodeks cywilny."
        );
        assertEquals(
            List.of(
                "Ten akt ma już skrót 'k.c.', wprowadzony w wierszu 3; "
                    + "zamiast 'ustawę z 23 kwietnia 1964 r. - Kodeks cywilny' napisz 'k.c.'"
            ), found.stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Strony stosują art. 5 ustawy z 23 kwietnia 1964 r. - Kodeks cywilny.",
            "Strony stosują ustawę z 24 kwietnia 1964 r. - Kodeks cywilny.",
            "Strony stosują ustawę z 23 kwietnia 1964 r. - Kodeks cywilny w brzmieniu pierwotnym (k.c.).",
            "Strony stosują k.c."
        }
    )
    void leavesOtherWordingAfterTheIntroductionToOtherFindings(String sentence, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new ActAbbreviation(true), "Ustawa z 23 kwietnia 1964 r. - Kodeks cywilny (k.c.) reguluje umowy. "
                + sentence
        );
        assertTrue(found.stream().noneMatch(finding -> finding.message().contains("Ten akt ma już skrót")));
    }

    @Test
    void trueAcceptsTheFullTitleInTheNextSectionAndFalseReportsIt(@TempDir Path root) {
        String body = "Kodeks cywilny (k.c.) obowiązuje.\n\n== Umowy\n\nKodeks cywilny reguluje umowy.";
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(true), body));
        assertEquals(1, findings(root, body).size());
    }

    @Test
    void trueAcceptsTheRepeatedIntroduction(@TempDir Path root) {
        assertEquals(
            List.of(), new LanguageText(root, Language.POLISH).checked(
                new ActAbbreviation(true),
                "Kodeks cywilny (k.c.).\n\n== Umowy\n\nKodeks cywilny (k.c.)."
            )
        );
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body);
    }
}
