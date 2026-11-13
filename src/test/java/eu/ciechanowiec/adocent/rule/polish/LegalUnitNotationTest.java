package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A statutory reference has one written form for its label and suffix letters, and each finding names its repair.
 */
class LegalUnitNotationTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"Przepis art. 14na k.s.h. określa wyjątek.", "Przepis art. 119zzk k.s.h. określa wyjątek.",
            "Przepisy art. 14k-14nb k.s.h. określają wyjątek.", "Przepis art. 13 § 2a k.s.h. określa wyjątek.",
            "Przepisy art. 21^1^a i 21^1^ab k.s.h. określają wyjątek.", "Przepis § 2ab ust. 1 k.s.h. określa wyjątek."}
    )
    void acceptsUpToThreeAttachedLowercaseSuffixLetters(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Przepis art. 14 na k.s.h. określa wyjątek.|art. 14 na|art. 14na
            Przepis art. 14NA k.s.h. określa wyjątek.|art. 14NA|art. 14na
            Przepis art. 13 § 2A k.s.h. określa wyjątek.|§ 2A|§ 2a
            Przepisy art. 14 na-14 nb k.s.h. określają wyjątek.|art. 14 na-14 nb|art. 14na-14nb
            Przepis art. 119ZZK k.s.h. określa wyjątek.|art. 119ZZK|art. 119zzk
            """
    )
    void attachesSuffixLettersInLowercase(String body, String written, String expected, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(
            List.of("Write '%s' instead of '%s'".formatted(expected, written)),
            found.stream().map(Finding::message).toList()
        );
        assertEquals(Optional.of(expected), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Przepisy od art. 14 do art. 15 k.s.h. określają wyjątek.",
            "Przepis art. 14 na podstawie umowy stosuje się odpowiednio.", "Przepisy art. 14 i k.s.h. obowiązują.",
            "Przepis art. 14 lub k.s.h. obowiązuje."}
    )
    void joinsNoSpacedWordThatIsNotFollowedByTheActOrARange(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertTrue(found.stream().noneMatch(finding -> finding.message().startsWith("Write")), found.toString());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Artykuł 9 ust. 1 k.s.h. określa wyjątek.|Artykuł 9|Art. 9
            Zgodnie z artykułem 9 k.s.h. spółka działa.|artykułem 9|art. 9
            W artykule 6 k.s.h. ustawodawca określa wyjątek.|artykule 6|art. 6
            Przepis artykułu 14na k.s.h. określa wyjątek.|artykułu 14na|art. 14na
            Artykuły 5 i 6 k.s.h. określają wyjątek.|Artykuły 5 i 6|Art. 5 i 6
            artykuł 7 k.s.h. określa wyjątek.|artykuł 7|Art. 7
            Spółka stosuje Artykuł 8 k.s.h. odpowiednio.|Artykuł 8|art. 8
            Spółka działa.footnote:[Przypis.] Artykuł 10 k.s.h. określa wyjątek.|Artykuł 10|Art. 10
            Paragraf 7 ust. 2 k.s.h. określa wyjątek.|Paragraf 7|§ 7
            Wyjątek zawarto w paragrafie 7 k.s.h. wprost.|paragrafie 7|§ 7
            """
    )
    void abbreviatesAnArticleWrittenAsAFullWord(String body, String written, String expected, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(
            List.of("Write '%s' instead of '%s'".formatted(expected, written)),
            found.stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Obowiązek z ust. 1 niniejszego artykułu wygasa.", "Artykuł autora omawia spółki.",
            "Artykuły prasowe opisują spór."}
    )
    void leavesTheFullWordWithoutAFollowingDesignationAlone(String body, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertTrue(found.stream().noneMatch(finding -> finding.message().contains("rtyku")), found.toString());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Przepisy art. 33 ust. 1 oraz 34 ust. 1 k.s.h. obowiązują.|art.|34
            Przepisy art. 274b § 1 oraz 180 § 1 k.s.h. obowiązują.|art.|180
            Przepisy art. 5 § 1 ust. 2 i 3 ust. 4 k.s.h. obowiązują.|§|3
            """
    )
    void namesTheBroaderLabelASwallowedListItemNeeds(
        String body, String label, String item, @TempDir Path root
    ) {
        List<Finding> found = findings(root, body);
        assertEquals(
            List.of("Repeat '%s' before '%s'".formatted(label, item)), found.stream().map(Finding::message).toList()
        );
        assertEquals(body.indexOf(" " + item + " ") + 2, found.getFirst().span().startColumn());
    }

    @Test
    void keepsTheOrderMessageWhenNoListSwallowsAnItem(@TempDir Path root) {
        assertEquals(
            List.of("Write legal units once each in this order: 'art. § ust. pkt ppkt lit. tiret zd.'"),
            findings(root, "Przepis art. 5 ust. 1 ust. 2 k.s.h. obowiązuje.").stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Przepis art. 50a. ust. 1 k.s.h. obowiązuje.|50a
            Przepis art. 5 § 2. pkt 3 k.s.h. obowiązuje.|2
            Przepis art. 7. zd. 2 k.s.h. obowiązuje.|7
            """
    )
    void namesAStrayPeriodInsideOneReference(String body, String designation, @TempDir Path root) {
        List<Finding> found = findings(root, body);
        assertEquals(
            List.of("Remove the period after '%s'".formatted(designation)),
            found.stream().map(Finding::message).toList()
        );
        assertEquals(Optional.of(""), found.getFirst().replacement());
        assertEquals(body.indexOf(designation + ".") + designation.length() + 1, found.getFirst().span().startColumn());
    }

    @Test
    void keepsAPeriodBeforeAParagraphSignAsASentenceEnd(@TempDir Path root) {
        List<Finding> found = findings(root, "Strony stosują art. 5. § 1 umowy określa termin.");
        assertTrue(found.stream().noneMatch(finding -> finding.message().startsWith("Remove")), found.toString());
    }

    @Test
    void quotesAReferenceWithoutTheParenthesesAroundIt(@TempDir Path root) {
        String body = "Sąd oddalił powództwo w pozostałym zakresie (pkt 2).";
        List<Finding> found = findings(root, body);
        assertEquals(
            List.of(
                "Add the cited act's abbreviation immediately after 'pkt 2', "
                    + "or link the document's own provision with an xref"
            ),
            found.stream().map(Finding::message).toList()
        );
        assertEquals(body.indexOf("pkt 2)") + "pkt 2".length(), found.getFirst().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {".Artykuł 12", ".Art. 12", ".§ 3", ".Artykuł 14na"})
    void skipsABlockTitleThatOnlyLabelsItsOwnProvision(String title, @TempDir Path root) {
        assertEquals(List.of(), findings(root, title + "\nKonsument może odstąpić od umowy."), title);
    }

    @Test
    void stillChecksAReferenceInsideABlockTitleWithOtherWording(@TempDir Path root) {
        assertEquals(
            List.of(
                "Add the cited act's abbreviation immediately after 'art. 5', "
                    + "or link the document's own provision with an xref"
            ),
            findings(root, ".Stosowanie art. 5\nKonsument może odstąpić od umowy.").stream().map(Finding::message)
                .toList()
        );
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new LegalUnitReference(), body);
    }
}
