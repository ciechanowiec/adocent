package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class JournalCountReadingTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void masksCompleteAddressesAndRetainsNeighboringQuantitiesAndOffsets(Language language) {
        for (
            String address : List.of(
                "Dz. U. z 2024 r. poz. 18", "Dz.U. 2024 poz. 18", "dz.u. 2024 poz. 18",
                "Dz. U. z 2000 r. Nr 94, poz. 1037",
                "M. P. z 2023 r. poz. 100", "Dz. Urz. Woj. Mazowieckiego z 2026 r. poz. 1",
                "Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46", "Dz.Urz. UE L 169 z 30.06.2017, s. 46",
                "Dz. Urz. UE L, 2024/1689 z 12 lipca 2024 r.",
                "Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.",
                "Dz.U. L, 2024/1967, 15.7.2024", "Dz.U. C, C/2025/4390, 9.9.2025", "Dz.U C, C/2025/4390, 9.9.2025",
                "Dz. U.\nz 2024 r. poz. 18", CodePointText.decoded("Dz.[U+00A0]U. z 2024 r. poz. 18")
            )
        ) {
            assertAddressQuantities(address, language);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsUnrelatedNumbersAndStandaloneYearsAvailable(Language language) {
        List<CountMatch> found = new CountReading(
            "Dz. Urz. Min. Fin. opisuje 3 projekty. Drugi adres to Dz. U. z 2024 r. poz. 18.", language, false
        ).matches();
        assertEquals(List.of("count:3"), found.stream().map(match -> match.signal().name()).toList());
        assertEquals("count:2024", new CountReading("2024", language, false).matches().getFirst().signal().name());
        assertEquals(1, new CountReading("Dz. U. z 2024", language, false).matches().size());
        assertEquals(2, new CountReading("L 169 46", language, false).matches().size());
        assertEquals(1, new CountReading("Collected 2024 samples", language, false).matches().size());
    }

    private static void assertAddressQuantities(String address, Language language) {
        assertEquals(List.of(), new CountReading(address, language, false).matches(), address);
        String text = "3 (" + address + ") 4";
        List<SignalMatch> matches = new CountReading(text, language, false).matches().stream()
            .map(CountMatch::signal).toList();
        assertEquals(
            List.of(new SignalMatch("count:3", 0, 1), new SignalMatch("count:4", text.length() - 1, 1)), matches,
            address
        );
    }
}
