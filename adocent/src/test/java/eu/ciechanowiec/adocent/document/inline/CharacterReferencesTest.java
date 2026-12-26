package eu.ciechanowiec.adocent.document.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * References retain literal replacement characters and unknown or invalid spellings.
 */
class CharacterReferencesTest {

    @ParameterizedTest
    @CsvSource(
        value = {"&amp;|&", "&#65;|A", "&#x41;|A", "&#36;|$", "&#92;|\\", "&unknown;|&unknown;",
            "&#999999999999;|&#999999999999;", "&#x110000;|&#x110000;", "&lt;b&gt;|<b>"}, delimiter = '|'
    )
    void resolvesOnlyEstablishedCharacterReferences(String written, String expected) {
        assertEquals(expected, new CharacterReferences(written).resolved());
    }
}
