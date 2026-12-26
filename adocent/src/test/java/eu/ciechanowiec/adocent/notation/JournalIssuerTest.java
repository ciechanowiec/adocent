package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A closed issuer list recognizes the spellings of one issuer without claiming another issuer's name.
 */
class JournalIssuerTest {

    private static final JournalIssuer POMORSKIE = new JournalIssuer("Woj. Pom.", "Województwa Pomorskiego");

    private static final JournalIssuer KUJAWSKO_POMORSKIE = new JournalIssuer(
        "Woj. Kuj.-Pom.", "Województwa Kujawsko-Pomorskiego"
    );

    @ParameterizedTest
    @ValueSource(
        strings = {"Woj. Pom.", "Woj. Pomorskiego", "Województwa Pomorskiego", "Woj.Pom.", "woj. pomor.", "Woj Pom"}
    )
    void recognizesTheSpellingsOfOneIssuer(String written) {
        assertTrue(POMORSKIE.named(written), written);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Woj. Kuj.-Pom.", "Woj. Kuj. - Pom.", "Województwa Kujawsko-Pomorskiego"})
    void alignsEachHyphenatedPart(String written) {
        assertTrue(KUJAWSKO_POMORSKIE.named(written), written);
        assertFalse(POMORSKIE.named(written), written);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Woj. Zach.", "Woj. Podl.", "Woj. Mpom.", "Woj.", "Pom.", "Woj. Pom. Zach."})
    void refusesAnotherIssuerOrAnIncompleteName(String written) {
        assertFalse(POMORSKIE.named(written), written);
        assertFalse(KUJAWSKO_POMORSKIE.named(written), written);
    }
}
