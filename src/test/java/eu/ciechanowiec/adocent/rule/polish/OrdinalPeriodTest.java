package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How a Polish ordinal number written in digits is read.
 *
 * <p>A number directly before roku życia, dniu, tygodniu or miesiącu can only be an ordinal and
 * takes a period. A year before roku, a cardinal number before its plural noun, a date, a decimal
 * number and a number that already carries its period are left alone.
 */
class OrdinalPeriodTest {

    private static final int NUMBER_COLUMN = 12;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Świadczenie przysługuje do ukończenia 18 roku życia.",
            "Szczepienie przed ukończeniem 14 roku życia wymaga dwóch dawek.",
            "Uczeń może otrzymać paszport do 25 roku życia.",
            "W 14 dniu od zakażenia pojawia się wysypka.",
            "W 2-3 dniu choroby pojawia się gorączka.",
            "Kontrola odbywa się w 2 tygodniu leczenia.",
            "Badanie wykonuje się w 3 miesiącu ciąży.",
            "Grupa obejmuje osoby od 20 do 44 roku życia.",
            "Dziecko do ukończenia  przez nie 18  roku  życia otrzymuje świadczenie.",
            "Wynik przychodzi w 5 Dniu badania."
        }
    )
    void reportsANumberBeforeANounOnlyAnOrdinalPrecedes(String body, @TempDir Path root) {
        assertEquals(1, findings(root, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Świadczenie przysługuje do ukończenia 18. roku życia.",
            "W 14. dniu od zakażenia pojawia się wysypka.",
            "Ustawa weszła w życie w 2020 roku.",
            "W 2020 roku życie w mieście się zmieniło.",
            "Dziecko ma 18 lat, a leczenie trwa 3 dni.",
            "Wizyta odbyła się 1 czerwca.",
            "Leczenie trwa 2 tygodnie i 3 miesiące.",
            "Po 1,5 roku życia dziecko chodzi samodzielnie.",
            "Wersja 2.3 dniu wcześniej trafiła do testów.",
            "Model A18 dniu pracy nie zmienia.",
            "Spotkanie w 14 dniach roboczych.",
            "Polecenie `do 18 roku życia` jest przykładem."
        }
    )
    void leavesACardinalAYearADateAndAWrittenPeriod(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @Test
    void marksTheNumberAndOffersItWithItsPeriod(@TempDir Path root) {
        List<Finding> found = findings(root, "W stanie z 14 dniu nic się nie zmienia.");
        assertEquals(1, found.size());
        Finding finding = found.getFirst();
        assertEquals(NUMBER_COLUMN, finding.span().startColumn());
        assertEquals(NUMBER_COLUMN + 1, finding.span().endColumn());
        assertEquals(Optional.of("14."), finding.replacement());
        assertEquals(
            "Liczebnik porządkowy wymaga kropki: napisz '14. dniu' zamiast '14 dniu'", finding.message()
        );
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new OrdinalPeriod(), body);
    }
}
