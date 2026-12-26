package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A unit symbol after a number read as notation rather than as a misspelled word.
 */
class UnitSymbolTest {

    private static final char NO_BREAK = 0xA0;

    private static final String MIXED_CASE = "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The lamp emits light at 254 nm inside the chamber.",
            "UV-B covers the band from 315&#8211;280 nm.",
            "The buffer holds 64 kB of data.",
            "The lamp emits light at 254{nbsp}nm inside the chamber.",
            // A no-break space stands before the unit.
            "The lamp emits light at 254" + NO_BREAK + "nm inside the chamber.",
            "The filter passes light (about 310 nm) to the sensor.",
            "The lamp emits light at 254 https://example.test/nanometre[nm] inside the chamber.",
            "The air holds 25 µg of dust in each cubic meter.",
            "The sample holds 3 μg of lead in each kilogram.",
            "The sheet withstands 130 GPa before it breaks.",
            "The pipe holds 5 MPa and the tire holds 220 kPa.",
            "The film conducts 5300 W/mK of heat.",
            "The cells measure 2 μm across."
        }
    )
    void raisesNothingForAUnitAfterANumberInEnglishText(String body) {
        assertEquals(List.of(), this.flagged(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Filtr zatrzymuje cząstki o średnicy 5 µm i większe.",
            "Cząstki mają od 2&#8211;5 µm średnicy.",
            "Zmiana trwa 8 h bez przerwy.",
            "Filtr zatrzymuje cząstki o średnicy 5{nbsp}µm i większe.",
            // A no-break space stands before the unit.
            "Filtr zatrzymuje cząstki o średnicy 5" + NO_BREAK + "µm i większe.",
            "Filtr zatrzymuje pył (około 10 µm) przed czujnikiem.",
            "Filtr zatrzymuje cząstki o średnicy 5 https://example.test/mikrometr[µm] i większe.",
            "Powietrze zawiera 25 µg pyłu w metrze sześciennym.",
            "Próbka zawiera 3 μg ołowiu w kilogramie.",
            "Arkusz wytrzymuje 130 GPa przed pęknięciem.",
            "Rura wytrzymuje 5 MPa, a opona 220 kPa.",
            "Warstwa przewodzi ciepło 5300 W/mK bez strat.",
            "Komórki mają 2 μm średnicy."
        }
    )
    void raisesNothingForAUnitAfterANumberInPolishText(String body) {
        assertEquals(List.of(), this.flagged(Language.POLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The nm value is shown below.|nm",
            "The lamp emits light at two nm inside the chamber.|nm",
            "Open the kB column in the report.|kB",
            "The lamp emits light at 254 nmm inside the chamber.|nmm",
            "Read about the https://example.test/nanometre[nm] symbol first.|nm",
            "The µg column lists the dust.|µg"
        }
    )
    void keepsTheFindingAwayFromANumberInEnglishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wartość µm podano poniżej.|µm",
            "Filtr zatrzymuje cząstki o średnicy pięć µm i większe.|µm",
            "Otwórz kolumnę h w raporcie.|h",
            "Filtr zatrzymuje cząstki o średnicy 5 µmm i większe.|µmm",
            "Przeczytaj o symbolu https://example.test/mikrometr[µm] najpierw.|µm",
            "Kolumna µg podaje ilość pyłu.|µg",
            "Stężenie wynosi 40 µg/m3 w zimie.|m3"
        }
    )
    void keepsTheFindingAwayFromANumberInPolishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.POLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Arkusz wytrzymuje 130 GPa przed pęknięciem.|-",
            "Warstwa przewodzi ciepło 5300 W/mK bez strat.|-",
            "Warstwa przewodzi ciepło 5300 https://example.test/wat[W/mK^] bez strat.|-",
            "Jednostka GPa opisuje ciśnienie.|GPa",
            "Wartość W/mK podano niżej.|mK"
        }
    )
    void readsAMixedCaseUnitAfterANumberAsNotationInPolishText(String body, String word) {
        List<String> expected = "-".equals(word) ? List.of() : List.of(word);
        assertEquals(
            expected, new SpellingFindings(this.root, Language.POLISH).raised(body, MIXED_CASE).stream()
                .map(SpelledWord::word).toList()
        );
    }

    private List<String> flagged(Language language, String body) {
        return new SpellingFindings(this.root, language).raised(body).stream().map(SpelledWord::word)
            .toList();
    }
}
