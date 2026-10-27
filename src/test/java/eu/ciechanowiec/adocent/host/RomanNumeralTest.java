package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.notation.RomanNumeral;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Canonical Roman form is a syntax check, independent of a court's actual division inventory. */
class RomanNumeralTest {

    private static final int MANY_THOUSANDS = 100;

    @ParameterizedTest
    @ValueSource(strings = {"I", "III", "IV", "IX", "XL", "XC", "CD", "CM", "MMMCMXCIX", "MMMM", "iv", "mcmxcix"})
    void acceptsCanonicalOrderWithoutRestrictingThousandsOrLetterCase(String written) {
        assertTrue(new RomanNumeral(written).valid(), written);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "IIII", "IIV", "VX", "IL", "ICM", "XXL", "XXXX", "DD", "CCM", "I I", "0", "4", "Ⅳ"})
    void rejectsInvalidOrderingRepetitionAndOtherNumeralSystems(String written) {
        assertFalse(new RomanNumeral(written).valid(), written);
    }

    @Test
    void imposesNoNewValueCapOnCourtIdentifiers() {
        assertTrue(new RomanNumeral("M".repeat(MANY_THOUSANDS) + "CMXCIX").valid());
    }
}
