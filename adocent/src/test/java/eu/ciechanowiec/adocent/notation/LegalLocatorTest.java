package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.CodePointText;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A statutory locator accounts for every character and preserves the catalog hierarchy.
 */
class LegalLocatorTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "art. 210", " art. 210 § 1 ", "art. 21^2^ § 1^1^", "art. 5a ust. 2a pkt 4 lit. b",
            "art. 1-3", "art. 1 i 3", "art. 1, 3 oraz 5-7", "art. 1 ust. 2 and 4",
            "art. 1 § 1 ust. 1 pkt 1 ppkt a lit. b tiret drugie zd. pierwsze", "art.\n210\t§[U+00A0]1",
            "[U+00A0]art.[U+2003]210[U+00A0]§[U+00A0]1[U+00A0]", "§ 1", "§ 1 ust. 2 pkt 3", "§ 1^1^-1^3^",
            "§ 1 i 3", "ust. 1 pkt 2", "pkt 1 lit. a", "ppkt a", "lit. a", "zd. pierwsze", "tiret drugie"
        }
    )
    void acceptsWholeLocatorsInTheDeclaredGrammar(@ConvertWith(CodePointText.class) String locator) {
        assertTrue(LegalLocator.read(locator).isPresent(), locator);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "", " ", "page 1", "art.210", "art. 210 §1", "art. 1ust. 2", "§ 1 art. 210",
            "art. 1 § 2 § 3", "art. 1 lit. a pkt 2", "art. 1 k.s.h.", "prefix art. 1",
            "art. 1 suffix", "art. 1 w zw. z art. 2", "art. 1 nonsense § 2", "art. 1, § 2",
            "Art. 1", "art. 21²", "art. 21(2)", "art. 21.2", "art. 1 lit. aa", "art. 1 pkt 2)",
            "§1", "§ 1 r.p.", "motyw 75", "motywy 75 i 76", "§ 1 pkt 2 ust. 1", "§ 1 § 2", "§ 1 suffix", "§ 1^1",
            "ust. 1 § 2"
        }
    )
    void rejectsPartialReversedAndMalformedLocators(String locator) {
        assertFalse(LegalLocator.read(locator).isPresent(), locator);
    }
}
