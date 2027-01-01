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
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Each prose reference identifies its act within its own owner, independently of citation locators.
 */
class ActReferenceSuffixTest {

    private static final String MISSING = "Dodaj skrót przywoływanego aktu bezpośrednio po '";

    private static final String OWN = "' albo odwołanie xref do przepisu tego dokumentu";

    private static final String TITLED = "Zakończ '";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis art. 210 § 1 reguluje umowę.",
            "Przepis art. 210 § 1.",
            "Przepis art. 210 § 1 ustawy reguluje umowę.",
            "Przepis art. 210 § 1 ksh reguluje umowę.",
            "Przepis art. 210 § 1 Kodeksu spółek handlowych reguluje umowę.",
            "Przepis art. 210 § 1 dotyczy umowy według k.s.h.",
            "Przepis art. 210 § 1. K.s.h. reguluje umowę.",
            "Przepis art. 210 § 1\n\nk.s.h. reguluje umowę.",
            "Przepis art. 210 § 1 w zw. z art. 17 § 1 k.s.h. reguluje umowę.",
            "Przepis art. 210 § 1 k.s.h. w zw. z art. 17 § 1 reguluje umowę.",
            "Przepis art. 210 § 1, art. 17 § 1 k.s.h. reguluje umowę.",
            "Przepis art. 210 § 1 art. 17 § 1 k.s.h. reguluje umowę.",
            "Przepis § 1 § 2 k.s.h. reguluje umowę.",
            "Przepis pkt 1 ust. 2 pkt 3 k.s.h. reguluje umowę.",
            "Przepis ust. 1 pkt 2 ust. 2 pkt 3 k.s.h. reguluje umowę.",
            "Przepis art.\n210 § 1 reguluje umowę.",
            "Przepis art. 210 § 1 `fragment` k.s.h. reguluje umowę.",
            "== Art. 210 § 1\n\nPrzepis reguluje umowę.",
            ". Art. 210 § 1\n. K.s.h. reguluje umowę.",
            "[cols=\"1,1\"]\n|===\n|Przepis art. 210 § 1 |k.s.h.\n|===",
            ".Art. 210 § 1\n----\nPrzykład\n----",
            "Sprawa.footnote:[Przepis art. 210 § 1 reguluje umowę.]",
            "Sprawa.footnote:[Przepis art.\n210 § 1 reguluje umowę.]",
            "Sprawa.footnote:[Przepis art. 210 § 1.] k.s.h. reguluje umowę.",
            "Przepis art. 210 § 1.footnote:[K.s.h. reguluje umowę.]",
            "Sprawa.footnote:[Przepis art. 210 § 1.]footnote:[K.s.h. reguluje umowę.]",
            "Przepis art.[U+00A0]210[U+202F]§[U+00A0]1 reguluje umowę.",
            "Przepis *art. 210 § 1* reguluje umowę."
        }
    )
    void requiresAnAbbreviationWithoutBorrowingOneFromAnotherReferenceOrOwner(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        List<Finding> missing = missing(root, body);
        assertEquals(1, missing.size(), missing.toString());
        assertEquals(Optional.empty(), missing.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis art. 210 § 1 k.s.h. reguluje umowę.",
            "Przepis art. 210 § 1 KSH reguluje umowę.",
            "Przepis art. 210 § 1 K.S.H. reguluje umowę.",
            "Przepis art. 210 § 1 k.s.h reguluje umowę.",
            "Przepis art. 210 § 1\nk.s.h. reguluje umowę.",
            "Przepis art. 58 § 1 k.c. w zw. z art. 17 § 1 k.s.h. reguluje umowę.",
            "Przepis art. 58 § 1 k.c. art. 17 § 1 k.s.h. reguluje umowę.",
            "Przepisy art. 210-211 § 1 k.s.h. regulują umowę.",
            "Przepisy art. 210, 211 i 212 k.s.h. regulują umowę.",
            "Przepis (art. 210 § 1 k.s.h.) reguluje umowę.",
            "Przepis art. 210 § 1[U+00A0]k.s.h. reguluje umowę.",
            "Przepis art.[U+00A0]210[U+202F]§[U+00A0]1[U+202F]k.s.h. reguluje umowę.",
            "Przepis tiret dwudzieste[U+00A0]pierwsze k.s.h. reguluje umowę.",
            "Przepis *art. 210 § 1* _k.s.h._ reguluje umowę.",
            "== Art. 210 § 1 k.s.h.\n\nPrzepis reguluje umowę.",
            ". Art. 210 § 1 k.s.h.\n. Art. 17 § 1 k.s.h.",
            "[cols=\"1,1\"]\n|===\n|Przepis art. 210 § 1 k.s.h. |Przepis art. 17 § 1 k.s.h.\n|===",
            ".Art. 210 § 1 k.s.h.\n----\nPrzykład\n----",
            "Sprawa.footnote:[Przepis art. 210 § 1 k.s.h. reguluje umowę.]",
            "Sprawa.footnote:opis[Przepis art. 210 § 1 k.s.h. reguluje umowę.] Dalej.footnote:opis[]",
            "Przykład `art. 210 § 1` zachowuje zapis.",
            "[quote]\n____\nArt. 210 § 1 reguluje umowę.\n____",
            "[quote]\n____\nSprawa.footnote:[Art. 210 § 1 reguluje umowę.]\n____",
            "[quote]\n--\nSprawa.footnote:[Art. 210 § 1 reguluje umowę.]\n--",
            "[quote]\nSprawa.footnote:[Art. 210 § 1 reguluje umowę.]",
            "Sprawa.footnote:[_Art. 210 § 1_, wydanie pierwsze.]"
        }
    )
    void acceptsARecognizableSuffixAndPreservesProtectedWording(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @Test
    void requiresEveryReferenceInARelationToNameItsOwnAct(@TempDir Path root) {
        List<Finding> missing = missing(root, "Przepis art. 58 § 1 w zw. z art. 17 § 1 reguluje umowę.");
        assertEquals(
            List.of(MISSING + "art. 58 § 1" + OWN, MISSING + "art. 17 § 1" + OWN),
            missing.stream().map(Finding::message).toList()
        );
    }

    @Test
    void keepsTheMessageSpecificWithoutInventingATitle(@TempDir Path root) {
        Finding missing = missing(root, "Przepis art. 210 § 1 reguluje umowę.").getFirst();
        assertEquals(MISSING + "art. 210 § 1" + OWN, missing.message());
        assertEquals("Przepis ".length() + 1, missing.span().startColumn());
        assertEquals("Przepis art. 210 § 1".length(), missing.span().endColumn());
    }

    @Test
    void doesNotReadAnAbbreviationPeriodAsAnIndependentSentenceEnd(@TempDir Path root) {
        List<Finding> findings = findings(root, "Przepis art. 210 k.s.h. Art. 17 k.c. reguluje umowę.");
        assertEquals(1, findings.size());
        assertEquals(Optional.of("art. 17"), findings.getFirst().replacement());
    }

    @Test
    void leavesCitationLocatorsAndSourceTitlesUnitOnly(@TempDir Path root) {
        String body = """
            Przepis art. 210 § 1 k.s.h. reguluje umowę.footnote:[<<akt>>, art. 210 § 1: "+Treść art. 210 § 1.+".]

            Tytuł _Art. 210 § 1_ zachowuje zapis.

            == Źródła

            . [[akt,Akt]]_Akt_
            [horizontal.source-fields]
            Tytuł:: Art. 210 § 1
            Typ:: Raport
            Nie zarchiwizowano:: książka
            """;
        assertEquals(List.of(), findings(root, body));
    }

    @Test
    void preservesOrdinaryNoteQuotesButChecksTheirAuthorWrittenNeighbors(@TempDir Path root) {
        String body = """
            [quote]
            ____
            Art. 210 § 1 reguluje umowę.
            ____

            Sprawa.footnote:["Art. 210 § 1 reguluje umowę." Przepis art. 17 § 1 reguluje wyjątek.]
            """;
        List<Finding> found = missing(root, body);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("'art. 17 § 1'"));
    }

    @Test
    void readsATitleClauseOfAnyLength(@TempDir Path root) {
        String clause = "Przepis art. 210 § 1 ustawy z dnia 15 września 2000 r. " + "oraz, dalej, ".repeat(8_000);
        List<Finding> missing = missing(root, clause + "reguluje umowę.");
        assertEquals(1, missing.size());
        assertTrue(missing.getFirst().message().startsWith(TITLED), missing.getFirst().message());
    }

    private static List<Finding> missing(Path root, String body) {
        return findings(root, body).stream().filter(ActReferenceSuffixTest::missing).toList();
    }

    private static boolean missing(Finding finding) {
        return finding.message().startsWith(MISSING) || finding.message().startsWith(TITLED);
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new LegalUnitReference(), body);
    }
}
