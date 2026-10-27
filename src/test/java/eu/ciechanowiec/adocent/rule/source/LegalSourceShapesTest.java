package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class LegalSourceShapesTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "PROMULGATION|Dz. U. z 2012 r. poz. 1|Dz. U. z 2012 r. Nr 1, poz. 1",
            "PROMULGATION|Dz. U. z 2011 r. Nr 1, poz. 1|Dz.U. z 2011 r. Nr 1, poz. 1",
            "PROMULGATION|M. P. z 2023 r. poz. 100|M.P. z 2023 r. poz. 100",
            "PROMULGATION|Dz. Urz. Woj. Mazowieckiego z 2026 r. poz. 1|Dz. Urz. z 2026 r. poz. 1",
            "PROMULGATION|Dz. Urz. UE C 1 z 29 lutego 2024 r., s. 1|Dz. Urz. UE C 1 z 29 lutego 2023 r., s. 1",
            "PROMULGATION|Dz. Urz. UE L, 2024/1967 z 15 lipca 2024 r.|Dz. Urz. UE L 2024/1967 z 15 lipca 2024 r.",
            "PROMULGATION|Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.|"
                + "Dz. Urz. UE C, 2025/4390 z 9 września 2025 r.",
            "PROMULGATION|Dz. Urz. UE L, 2024/1689 z 12 lipca 2024 r.|Dz. Urz. UE L, 2024/1689 z 30 lutego 2024 r.",
            "PROMULGATION_LIST|Dz. U. z 2024 r. poz. 18; M. P. z 2023 r. poz. 100|Dz. U. z 2024 r. poz. 18 ze zm.",
            "ELI|DU/2024/18|DU/2024/0",
            "ELI|MP/2023/100|XX/2023/100",
            "CELEX|32017L1132|32017l1132",
            "CELEX|32025M12119|32025M12",
            "CELEX|12016E/TXT|12016E/txt",
            "CELEX|12016P/TXT|12016P/TEXT",
            "CELEX|12016E003|12016E03",
            "CELEX|32009L0164R(01)|32009L0164R01",
            "CELEX|02009L0156-20161018|02009L0156-201610",
            "ECLI|ECLI:EU:C:2017:804|ECLI:EU:C:17:804",
            "CASE_SIGNATURE|I ACa 456/20|I ACA 456/20",
            "CASE_SIGNATURE|XVI GC 789/21|XVI GC 789/2021",
            "CASE_SIGNATURE|II SA/Wa 1234/21|II SA/WA 1234/21",
            "CASE_SIGNATURE|II FSK 789/19|II FSK 789",
            "CASE_SIGNATURE|C-106/16 PPU|C-106/16 ppu"
        }
    )
    void acceptsCanonicalShapesAndRejectsNearMisses(String shape, String valid, String invalid) {
        FieldShape declared = FieldShape.valueOf(shape);
        for (Language language : Language.values()) {
            assertTrue(declared.fits(valid, language), valid);
            assertFalse(declared.fits(invalid, language), invalid);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsBlankListsAndTrailingSeparators(Language language) {
        assertFalse(LegalFieldShape.PROMULGATION_LIST.fits("", language));
        assertFalse(LegalFieldShape.PROMULGATION_LIST.fits(";Dz. U. z 2024 r. poz. 18", language));
        assertFalse(LegalFieldShape.PROMULGATION_LIST.fits("Dz. U. z 2024 r. poz. 18; ", language));
        assertTrue(LegalFieldShape.PROMULGATION_LIST.fits("Dz. U. z 2024 r. poz. 18", language));
    }
}
