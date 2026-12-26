package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Typed unit spans preserve source positions and expose the same grammar without an act suffix.
 */
class LegalReferenceGrammarTest {

    @Test
    void retainsUnitKindsAndOffsetsForALocatorWithoutAnActAbbreviation() {
        String text = "art. 21^1^ § 1 ust. 2a pkt 3 ppkt b lit. c tiret drugie zd. 2";
        List<LegalUnitSpan> spans = new LegalReferenceGrammar(text).units();
        assertEquals(PolishLegalNotation.units(), spans.stream().map(LegalUnitSpan::unit).toList());
        assertEquals(text.length(), spans.getLast().match().end());
        assertEquals(List.of("21^1^"), spans.getFirst().designations());
        assertTrue(spans.stream().allMatch(LegalUnitSpan::validDesignations));
    }

    @Test
    void separatesARangeAndListFromTheFollowingUnit() {
        List<LegalUnitSpan> spans = new LegalReferenceGrammar("art. 21^1^-21^16^, 22 i 23 § 1").units();
        assertEquals(List.of("21^1^", "21^16^", "22", "23"), spans.getFirst().designations());
        assertEquals("§ 1", spans.getLast().match().group());
    }

    @Test
    void keepsAMalformedDesignationAvailableForDiagnostics() {
        LegalUnitSpan span = new LegalReferenceGrammar("ust.1ab").units().getFirst();
        assertEquals("ust.1ab", span.match().group());
        assertFalse(span.validDesignations());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            art. 34, a także w|art. 34
            ust. 1, o ile|ust. 1
            lit. a) lub na podstawie|lit. a)
            ust. 2 - po 30 dniach|ust. 2
            ust. 2, ma obowiązek|ust. 2
            art. 5, 6 i 7|art. 5, 6 i 7
            ust. 2 i 2a|ust. 2 i 2a
            lit. a, b lub c|lit. a, b lub c
            lit. a), i|lit. a), i
            art. 5 - 6|art. 5 - 6
            zd. pierwsze oraz drugie|zd. pierwsze oraz drugie
            § 1-2a|§ 1-2a
            lit. a-bc|lit. a-bc
            art. 5, 21¹|art. 5, 21¹
            """
    )
    void continuesAListOnlyWithADesignationOfTheSameKind(String text, String reference) {
        assertEquals(reference, new LegalReferenceGrammar(text).units().getFirst().match().group());
    }

    @ParameterizedTest
    @ValueSource(strings = {"pierwsze", "dziesiąte", "dwudzieste", "dwudzieste pierwsze", "setne"})
    void recognizesTheCatalogOrdinalComponents(String ordinal) {
        LegalUnitSpan span = new LegalReferenceGrammar("tiret " + ordinal).units().getFirst();
        assertEquals(List.of(ordinal), span.designations());
        assertTrue(span.validDesignations());
    }

    @ParameterizedTest
    @ValueSource(strings = {"kart. 1", "tiret otwiera wiersz", "poz. 18", "Nr 94", "s. 12", "t. 17"})
    void leavesOrdinaryWordsAndAuxiliaryNumericLabelsOutsideTheHierarchy(String text) {
        assertEquals(List.of(), new LegalReferenceGrammar(text).units());
    }
}
