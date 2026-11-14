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
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

class ActAbbreviationBoundaryTest {

    private static final int LONG_TITLE_SUBJECTS = 40;

    @ParameterizedTest
    @ValueSource(
        strings = {"Kodeks spółek\n\nhandlowych (k.s.h.).", "* Kodeks spółek\n* handlowych (k.s.h.).",
            "|===\n|Kodeks spółek |handlowych (k.s.h.)\n|===", "Kodeks spółek\n\n=== handlowych (k.s.h.)",
            "Kodeks spółek `handlowych` (k.s.h.).", "Kodeks spółek. handlowych (k.s.h.)."}
    )
    void doesNotJoinIndependentOrProtectedPartsIntoATitle(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Przed użyciem wprowadź 'k.s.h.'"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"`Kodeks cywilny (k.c.)`", "[quote]\n____\nKodeks cywilny (k.c.).\n____",
            "[source,text]\n----\nKodeks cywilny (k.c.).\n----", "// Kodeks cywilny (k.c.)."}
    )
    void doesNotBorrowAProtectedIntroduction(String introduction, @TempDir Path root) {
        List<Finding> found = findings(root, introduction + "\n\nPrzepis art. 5 k.c. określa wyjątek.");
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Przed użyciem wprowadź 'k.c.'"));
    }

    @Test
    void doesNotBorrowAnIntroductionFromACitation(@TempDir Path root) {
        String body = """
            Tekst.footnote:[<<akt>>, strona 1: "+Kodeks cywilny (k.c.)+".]

            Przepis art. 5 k.c. określa wyjątek.\
            """;
        assertEquals(1, findings(root, body).size());
    }

    @Test
    void ordinaryNotesCanIntroduceAnActButRemainSeparateOwners(@TempDir Path root) {
        assertEquals(
            List.of(), findings(
                root, """
                    Uwaga.footnote:[Kodeks cywilny (k.c.) określa wyjątek.]

                    Przepis art. 5 k.c. określa wyjątek.\
                    """
            )
        );
        assertEquals(1, findings(root, "Kodeks cywilny.footnote:[(k.c.) określa wyjątek.]").size());
    }

    @Test
    void protectsExactSourceTitles(@TempDir Path root) {
        String body = """
            Tytuł _Ustawa o fundacji rodzinnej (UFR)_ pozostaje bez zmian.

            [bibliography]
            == Źródła

            . [[akt,Akt]]_Ustawa o fundacji rodzinnej (UFR)_
            [horizontal.source-fields]
            Tytuł:: Ustawa o fundacji rodzinnej (UFR)
            Typ:: Raport
            Nie zarchiwizowano:: książka
            """;
        assertEquals(List.of(), findings(root, body));
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new ActTypeCase(), body));
    }

    @Test
    @SneakyThrows
    void preservesWrappedIntroductionsAcrossIncludedSourceFiles(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "cywilny (k.c.).\n\n== Umowy\n\nKodeks cywilny (k.c.).\n");
        List<Finding> found = findings(root, "Kodeks\ninclude::part.adoc[]");
        assertEquals(1, found.size(), found.toString());
        assertEquals(Path.of("part.adoc"), found.getFirst().span().path());
        assertEquals(5, found.getFirst().span().startLine());
        assertTrue(found.getFirst().message().contains("w wierszu 3 pliku dokument.pl.adoc"));
    }

    @Test
    void reportsEachUseBeforeTheActualIntroduction(@TempDir Path root) {
        List<Finding> found = findings(
            root, "Przepis art. 5 k.c. określa wyjątek. Kodeks cywilny (k.c.) reguluje umowy."
        );
        assertEquals(1, found.size());
        assertEquals("Przepis art. 5 ".length() + 1, found.getFirst().span().startColumn());
    }

    @Test
    void keepsOrdinaryUnknownAcronymsOutsideTheActRule(@TempDir Path root) {
        assertEquals(List.of(), findings(root, "D.N.A. i A.B.C. są etykietami. KSH jest etykietą."));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Ustawa z 15 września 2000 r.\n-\nKodeks spółek handlowych (k.s.h.).",
            "Ustawa[U+00A0]o[U+202F]fundacji rodzinnej (u.f.r.).", "Publikator to M.P. z 2024 r. poz. 20."}
    )
    void preservesWhitespaceAndRecognizableJournalNotation(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @Test
    void repairsLaterCaseWithoutDemandingAForbiddenRepeatedIntroduction(@TempDir Path root) {
        List<Finding> found = findings(root, "Kodeks cywilny (k.c.). Przepis art. 5 KC określa wyjątek.");
        assertEquals(1, found.size());
        assertEquals("Napisz 'k.c.' zamiast 'KC'", found.getFirst().message());
    }

    @Test
    void preservesACompanyFormEvenAfterAnActIntroducesTheSameLetters(@TempDir Path root) {
        assertEquals(List.of(), findings(root, "Statut archiwum (s.a.) określa zasady. ABC S.A. i DEF s.a. działają."));
    }

    @Test
    void malformedIntroductionsNeverEstablishLaterUses(@TempDir Path root) {
        assertEquals(2, findings(root, "Kodeks cywilny (KC). Przepis art. 5 k.c. określa wyjątek.").size());
        assertEquals(2, findings(root, "Kodeks cywilny (dalej: k.c.). Przepis art. 5 k.c. określa wyjątek.").size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Program HPV trwa. Ustawa o fundacji rodzinnej (HPV) reguluje fundacje. Szczepienie przeciw HPV trwa.",
            "Opinia Rady w sprawie szczepionek przeciw wirusowi (HPV) w zapobieganiu chorobie.\n\n== Program HPV",
            "Kodeks spółek handlowych (KC) reguluje spółki. Spółka stosuje KC odpowiednio."
        }
    )
    void reportsAMismatchedIntroductionOnlyWhereItStands(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("nie odpowiadają podanemu pełnemu tytułowi"), found.toString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ustawa o fundacji rodzinnej (u.p.r.). Przepis stosuje u.p.r. odpowiednio.",
            "Ustawa o fundacji rodzinnej (UPR). Przepis art. 5 UPR określa wyjątek."
        }
    )
    void stillChecksDottedAndReferencedUsesAfterAMismatchedIntroduction(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(2, found.size(), found.toString());
        assertTrue(found.getLast().message().contains("bezpośrednio po pełnym tytule aktu"), found.toString());
    }

    @Test
    void aMatchingNoncanonicalIntroductionStillEstablishesLaterUses(@TempDir Path root) {
        List<Finding> found = findings(root, "Kodeks cywilny (KC) reguluje umowy. Umowę zawarto według KC w maju.");
        assertEquals(2, found.size(), found.toString());
        assertEquals(
            List.of(
                "Napisz 'k.c.' zamiast 'KC'",
                "Napisz 'k.c.' zamiast 'KC' i wprowadź ten skrót bezpośrednio po pełnym tytule aktu"
            ),
            found.stream().map(Finding::message).toList()
        );
    }

    @Test
    void aCompanySpellingInsideAnActIntroductionStillNeedsTheActNotation(@TempDir Path root) {
        List<Finding> found = findings(root, "Statut archiwum (S.A.) określa zasady.");
        assertEquals(1, found.size());
        assertEquals("Napisz 's.a.' zamiast 'S.A.'", found.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void checksALongActTitleWithoutAnOptionalWordLimit(boolean matching, @TempDir Path root) {
        String title = "Ustawa o " + "archiwum i ".repeat(LONG_TITLE_SUBJECTS) + "bibliotece";
        String abbreviation = "u." + "a.".repeat(LONG_TITLE_SUBJECTS) + (matching ? "b." : "z.");
        List<Finding> found = findings(root, title + " (" + abbreviation + ") określa zasady.");
        assertEquals(matching ? 0 : 1, found.size(), found.toString());
        assertTrue(
            found.stream().allMatch(finding -> finding.message().contains("nie odpowiadają podanemu pełnemu tytułowi"))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"art. 100 zd. 1", "art. 87 ust. 2 zd. 2", "art. 5 zd. pierwsze", "art. 5 tiret drugie"})
    void readsAFollowingUnitLabelAsPartOfTheReference(String reference, @TempDir Path root) {
        assertEquals(
            List.of(), findings(root, "Kodeks cywilny (k.c.) obowiązuje. Przepis " + reference + " k.c. działa.")
        );
    }

    @Test
    void stillReadsTheActAfterTheUnitLabel(@TempDir Path root) {
        List<Finding> found = findings(root, "Przepis art. 87 ust. 2 zd. 2 uptu określa wyjątek.");
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Napisz 'u.p.t.u.' zamiast 'uptu'"), found.toString());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body);
    }
}
