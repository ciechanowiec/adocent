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
 * Statutory references preserve identifier values and leave quoted and literal evidence intact.
 */
class LegalUnitReferenceTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            art. 4 § 1 pkt 4 lit. a) k.s.h.|lit. a
            art. 299 §1 k.s.h.|§ 1
            art. 299 par. 1 k.s.h.|§ 1
            Art. 210 § 1 k.s.h.|art. 210
            art. 21¹ § 1 k.s.h.|art. 21^1^
            art. 300⁹⁷ § 1 k.s.h.|art. 300^97^
            art. 300(15) § 2 k.s.h.|art. 300^15^
            art. 300.15 § 2 k.s.h.|art. 300^15^
            art. 21^1^-21¹⁶ k.s.h.|art. 21^1^-21^16^
            § 1¹ k.s.h.|§ 1^1^
            § 1(2) k.s.h.|§ 1^2^
            pkt 3) k.s.h.|pkt 3
            ppkt b) k.s.h.|ppkt b
            art.210 k.s.h.|art. 210
            art. 7 ust. 2 pkt. 6 k.s.h.|pkt 6
            § 7 pkt. 12a k.s.h.|pkt 12a
            art. 4 pkt 2 ppkt. b k.s.h.|ppkt b
            """
    )
    void repairsOnlyNotationWithoutChangingTheIdentifier(String written, String canonical, @TempDir Path root) {
        List<Finding> found = findings(root, "Przepis " + written + " reguluje umowę.");
        assertEquals(1, found.size(), found.toString());
        assertEquals(Optional.of(canonical), found.getFirst().replacement());
        assertTrue(found.getFirst().message().contains(canonical));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis art. 210 § 1 k.s.h. reguluje umowę.",
            "Przepis § 1 r.s.k. określa wyjątek.", "Przepis § 1 ust. 2 pkt 3 r.s.k. określa wyjątek.",
            "Przepisy § 1^1^-1^3^ r.s.k. określają wyjątek.", "Przepisy § 1 i 3 r.s.k. określają wyjątek.",
            "Przepis art. 299 § 1 zd. 2 k.s.h. określa wyjątek.",
            "Przepis art. 4 § 1 pkt 4 ppkt b lit. a tiret drugie k.s.h. określa wyjątek.",
            "Przepis art. 21^1^-21^16^ k.s.h. reguluje umowę.",
            "Przepis art. 58 § 1 k.c. w zw. z art. 17 § 1 k.s.h. określa wyjątek.",
            "Art. 210 § 1 k.s.h. reguluje umowę.",
            "To przepis. Art. 210 § 1 k.s.h. reguluje umowę.",
            "Przepis art. 21^1^a § 1^2^ ust. 2a pkt 3b ppkt c lit. d k.s.h. określa wyjątek.",
            "Przepis ust. 2 i 2a k.s.h. określa wyjątek.",
            "Przepis art. 2, 3 i 4 k.s.h. określa wyjątek.",
            "Przepis zd. pierwsze oraz drugie k.s.h. określa wyjątek.",
            "Przepis tiret dwudzieste pierwsze k.s.h. określa wyjątek.",
            "Przepis art.\n210 § 1 k.s.h. reguluje umowę.",
            "Przepis art. 2,\n3 i 4 k.s.h. określa wyjątek.",
            "Przepis art. 4 § 1 pkt 2 k.s.h.\n\nust. 1 k.s.h. określa wyjątek.",
            ". Przepis art. 4 pkt 2 k.s.h.\n. Przepis ust. 1 k.s.h.",
            "Przepis art. 211 k.s.h. określa wyjątek.",
            "Zobacz ostatni pkt. Dalej opisano wyjątek.",
            "Przepis art. 7 ust. 2 pkt 6 k.s.h. określa wyjątek.",
            "Przepis (art. 4 § 1 lit. a k.s.h.) określa wyjątek.",
            "Przykład `art. 300(15)` zachowuje zapis.",
            "Wzór x¹ opisuje model, a 300.15 jest jego numerem.",
            "Znak tiret otwiera wiersz."
        }
    )
    void acceptsTheHierarchyListsAndIndependentLiteralNotation(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis art. 4 pkt 2 ust. 1 k.s.h. określa wyjątek.",
            "Przepis art. 4 § 1 § 2 k.s.h. określa wyjątek.",
            "Przepis § a k.s.h. określa wyjątek.",
            "Przepis ppkt 2 k.s.h. określa wyjątek.",
            "Przepis lit. ab k.s.h. określa wyjątek.",
            "Przepis ust. 2^1^ k.s.h. określa wyjątek.",
            "Przepis tiret 2 k.s.h. określa wyjątek.",
            "Przepis zd. 2a k.s.h. określa wyjątek.",
            "Przepis art. 151 i nast. k.s.h. określa wyjątek.", "Przepis art. 4 pkt 2\nust. 1 k.s.h. określa wyjątek.",
            "Przepis art. 151 i[U+00A0]nast.[U+202F]k.s.h. określa wyjątek.",
            "Przepis\nArt. 210 k.s.h. określa wyjątek.", "Przepis art.\n300(15) k.s.h. określa wyjątek."
        }
    )
    void reportsWrongDesignationKindsOrderAndAnUnstatedRange(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(1, findings(root, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== Art. 27.", "== Art. 27", "=== § 1.", "=== § 2a.", "== Art. 32a.", "==== art. 5.",
            "== Art. 21^1^.", "== Artykuł 27", "== Art. 119zzk."}
    )
    void skipsAHeadingThatOnlyLabelsItsOwnProvision(String heading, @TempDir Path root) {
        assertEquals(List.of(), findings(root, heading + "\n\nKonsument może odstąpić od umowy."), heading);
    }

    /*
     * Earlier members of a list name their act through the last member, so their findings ask for the
     * same form as its finding does. The counts give the findings asking for that form out of all
     * findings.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Przepisy art. 7, art. 60 i art. 102 ustawy o fundacji rodzinnej obowiązują.|3/3|zamiast jego tytułu
            Przepisy art. 7 oraz art. 60 ustawy o fundacji rodzinnej obowiązują.|2/2|zamiast jego tytułu
            Przepisy art. 7, art. 60 i art. 102 k.c. obowiązują.|2/2|Dodaj skrót przywoływanego aktu
            Przepis art. 7 i przepis art. 60 ustawy o fundacji rodzinnej obowiązują.|1/2|zamiast jego tytułu
            """
    )
    void asksEveryMemberOfAListForTheFormItsLastMemberNeeds(
        String prose, String counts, String message, @TempDir Path root
    ) {
        List<Finding> found = findings(root, prose);
        assertEquals(
            counts, found.stream().filter(finding -> finding.message().contains(message)).count() + "/" + found.size(),
            found.toString()
        );
    }

    /*
     * A recital is named by a full word in the case of its sentence and ends with its act like any
     * other reference.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Według motywów 75 i 76 k.s.h. ryzyko rośnie.|0
            Motyw 4 k.s.h. wyjaśnia cel.|0
            Zgodnie z motywem 12a k.s.h. przepis obowiązuje.|0
            Ten motyw powraca w powieści.|0
            Wybierz motyw z biblioteki i zapisz go.|0
            Ten artykuł z gazety opisuje spór.|0
            Każdy paragraf a nawet zdanie ma znaczenie.|0
            Według motywów 75 i 76 ryzyko rośnie.|1
            Według motywów 75 i 76 rozporządzenia 2016/679 ryzyko rośnie.|1
            """
    )
    void readsARecitalInTheCaseOfItsSentence(String prose, int expected, @TempDir Path root) {
        List<Finding> found = findings(root, prose);
        assertEquals(expected, found.size(), found.toString());
        assertTrue(found.stream().allMatch(finding -> finding.message().contains("motywów 75 i 76")), found.toString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== § 1 Informacje poufne", "== § 2. Postanowienia ogólne", "== § 2a Zmiana umowy",
            "== Art. 27. Odstąpienie od umowy", "== Art. 3 Definicje"}
    )
    void leavesATypedParagraphLabelToTheHeadingNumberRule(String heading, @TempDir Path root) {
        assertEquals(List.of(), findings(root, heading + "\n\nKonsument może odstąpić od umowy."), heading);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== § 2 Stosowanie art. 5", "== § 5 umowy a prawo konsumenckie", "== Art. 2 Stosowanie § 5",
            "== Art. 5 ust. 2 umowy"}
    )
    void stillChecksAReferenceAfterOrInsteadOfATypedParagraphLabel(String heading, @TempDir Path root) {
        List<Finding> found = findings(root, heading + "\n\nKonsument może odstąpić od umowy.");
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().startsWith("Dodaj skrót przywoływanego aktu"), found.toString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== Stosowanie art. 5", "== Zmiana § 1",
            "== Art. 27 i art. 28", "Art. 27.", ". Art. 27.", "[.lead]\nArt. 27."}
    )
    void stillChecksAReferenceInsideAHeadingAndAnyLabelOutsideOne(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body + "\n\nKonsument może odstąpić od umowy.");
        assertTrue(
            found.stream().anyMatch(finding -> finding.message().startsWith("Dodaj skrót przywoływanego aktu")),
            found.toString()
        );
    }

    @Test
    void stillReportsAMalformedDesignationInsideAHeadingWithOtherWording(@TempDir Path root) {
        List<Finding> found = findings(root, "=== Zmiana ust. 2ab\n\nTekst.");
        assertEquals(2, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("z oznaczeniem w postaci"), found.toString());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Przepis art. 89 ust. 1, o ile to możliwe, obowiązuje.|art. 89 ust. 1
            Według art. 34, a także art. 5 k.s.h. sąd orzeka.|art. 34
            Termin z art. 27 ust. 2 - po 30 dniach mija.|art. 27 ust. 2
            Konsument z art. 21 ust. 2, ma obowiązek zapłaty.|art. 21 ust. 2
            Przepis pkt 4, w którym mowa o karze, obowiązuje.|pkt 4
            Przepis § 3 lub inny przepis obowiązuje.|§ 3
            """
    )
    void endsTheReferenceBeforeOrdinaryWordsAfterASeparator(String body, String reference, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(
            List.of(
                ("Dodaj skrót przywoływanego aktu bezpośrednio po '%s' "
                    + "albo odwołanie xref do przepisu tego dokumentu").formatted(reference)
            ),
            found.stream().map(Finding::message).toList()
        );
        assertEquals(body.indexOf(reference) + 1, found.getFirst().span().startColumn());
    }

    @Test
    void reportsTheBracketOnceTheFollowingWordsLeaveTheReference(@TempDir Path root) {
        List<Finding> found = findings(root, "Zgoda z art. 9 ust. 2 lit. a) lub na podstawie umowy wystarcza.");
        assertEquals(
            List.of(
                "Napisz 'lit. a' zamiast 'lit. a)'",
                "Dodaj skrót przywoływanego aktu bezpośrednio po 'art. 9 ust. 2 lit. a)' "
                    + "albo odwołanie xref do przepisu tego dokumentu"
            ), found.stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis lit. a, b lub c k.s.h. określa wyjątek.", "Przepis art. 5 - 6 k.s.h. określa wyjątek.",
            "Przepis art. 5 lub 6 k.s.h. określa wyjątek.", "Przepis pkt 1-3 k.s.h. określa wyjątek.",
            "Przepis § 1, 2 albo 3 k.s.h. określa wyjątek."
        }
    )
    void continuesAValidListOrRangeToTheActAbbreviation(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '"', textBlock = """
            Przepis ust. 1-2ab k.s.h. określa wyjątek.|Zapisz 'ust. 1-2ab' z oznaczeniem w postaci 'ust. N[a]'
            Przepis lit. a-bc k.s.h. określa wyjątek.|Zapisz 'lit. a-bc' z oznaczeniem w postaci 'lit. x'
            Przepis art. 5, 21¹ k.s.h. określa wyjątek.|Napisz 'art. 5, 21^1^' zamiast 'art. 5, 21¹'
            """
    )
    void stillReportsAMalformedRangeEndpointOrListNotation(String body, String message, @TempDir Path root) {
        assertEquals(List.of(message), findings(root, body).stream().map(Finding::message).toList());
    }

    @Test
    void preservesQuotedEvidenceAndExactSourceTitles(@TempDir Path root) {
        String body = """
            [quote]
            ____
            Art. 300(15) §1 pkt 3) pozostaje bez zmian.
            ____

            Tekst.footnote:[<<akt>>, strona 1: "+art. 300(15) §1 lit. a)+".]

            Tytuł _Art. 300(15) §1_ pozostaje bez zmian.

            [bibliography]
            == Źródła

            . [[akt,Akt]]_Akt_
            [horizontal.source-fields]
            Tytuł:: Art. 300(15) §1
            Typ:: Raport
            Nie zarchiwizowano:: książka
            """;
        assertEquals(List.of(), findings(root, body));
    }

    @Test
    void locatesTheMalformedUnitAtItsOriginalColumn(@TempDir Path root) {
        String body = "Przepis art. 4 §1 określa wyjątek.";
        Finding found = findings(root, body).getFirst();
        assertEquals(body.indexOf('§') + 1, found.span().startColumn());
        assertEquals(body.indexOf('§') + "§1".length(), found.span().endColumn());
    }

    @Test
    void locatesAReferenceWhoseDesignationWraps(@TempDir Path root) {
        Finding found = findings(root, "Przepis art.\n300.15 k.s.h. określa wyjątek.").getFirst();
        assertEquals(3, found.span().startLine());
        assertEquals(4, found.span().endLine());
        assertEquals(Optional.of("art. 300^15^"), found.replacement());
    }

    @ParameterizedTest
    @ValueSource(strings = {"§ 1", "§ 1 ust. 2 pkt 3", "§ 1 i 3", "§ 1^1^-1^3^"})
    void stillRequiresTheActAbbreviationAfterEveryParagraphReference(String reference, @TempDir Path root) {
        List<Finding> found = findings(root, "Przepis " + reference + " określa wyjątek.");
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("Dodaj skrót przywoływanego aktu bezpośrednio po"));
        assertTrue(found.getFirst().replacement().isEmpty());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new LegalUnitReference(), body);
    }
}
