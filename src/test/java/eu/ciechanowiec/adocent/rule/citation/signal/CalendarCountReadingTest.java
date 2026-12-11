package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Calendar dates and names ending in years preserve nearby quantities and their source positions.
 */
class CalendarCountReadingTest {

    private static final String QUANTITY = "2049";

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-dates/months.csv", numLinesToSkip = 1)
    void excludesEveryMonthInBothLanguagesWhileRetainingANearbyCount(
        String english, String nominative, String genitive, String locative
    ) {
        List.of(english + " 2032", "17 " + english + " 2032", english + " 17, 2032")
            .forEach(date -> assertNearbyCount(date, Language.ENGLISH));
        List.of(nominative + " 2032", "17 " + genitive + " 2032 r.", "w " + locative + " 2032 r.")
            .forEach(date -> assertNearbyCount(date, Language.POLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Collected 2032 samples.", "POLISH|Zebrano 2032 próbki.",
            "ENGLISH|Detected 2032 defects.", "POLISH|Wykryto 2032 błędy.",
            "ENGLISH|Processed 2032 records.", "POLISH|Przetworzono 2032 rekordy.",
            "ENGLISH|A team collected 2032 samples.", "POLISH|Zespół zebrał 2032 próbki.",
            "ENGLISH|The quantity is 2032.", "POLISH|Liczba wynosi 2032."
        }
    )
    void retainsQuantitiesAfterVerbsAndInOrdinaryProse(Language language, String text) {
        assertEquals(
            List.of(new SignalMatch("count:2032", text.indexOf("2032"), "2032".length())),
            signals(text, language), text
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Festival 2032", "POLISH|Festiwal 2032",
            "ENGLISH|Orion 2032", "POLISH|Orion 2032",
            "ENGLISH|Aurora-Nova 2032", "POLISH|Aurora-Nova 2032",
            "ENGLISH|Build 2032", "POLISH|Pokaz 2032"
        }
    )
    void preservesNamesIncludingAmbiguousNounsAndVerbs(Language language, String name) {
        assertEquals(List.of(), signals(name, language), name);
        assertNearbyCount(name, language);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|2032", "POLISH|2032", "ENGLISH|in 2032", "POLISH|2032 rok",
            "ENGLISH|in smarch 2032", "POLISH|w zorblu 2032",
            "ENGLISH|january_record 2032", "POLISH|styczniu_id 2032"
        }
    )
    void leavesStandaloneYearsAndUnknownMonthTokensAvailableAsCounts(Language language, String text) {
        assertEquals(List.of("count:2032"), signals(text, language).stream().map(SignalMatch::name).toList());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|january 2032", "POLISH|W STYCZNIU 2032 R.",
            "ENGLISH|OCTOBER 2032", "POLISH|w październiku 2032",
            "ENGLISH|17 May 2032", "POLISH|17 maja 2032r."
        }
    )
    void acceptsMonthCaseAndYearSuffixVariants(Language language, String date) {
        assertNearbyCount(date, language);
        assertNearbyCount(date.replace(' ', '\n'), language);
    }

    private static void assertNearbyCount(String date, Language language) {
        String unit = language == Language.ENGLISH ? " samples." : " próbek.";
        String text = date + ": " + QUANTITY + unit;
        assertEquals(text.length(), new NumericCountWording(text, language == Language.POLISH).masked().length());
        assertEquals(
            List.of(new SignalMatch("count:" + QUANTITY, text.indexOf(QUANTITY), QUANTITY.length())),
            signals(text, language), text
        );
    }

    private static List<SignalMatch> signals(String text, Language language) {
        return new CountReading(text, language, language == Language.POLISH).matches().stream()
            .map(CountMatch::signal).toList();
    }
}
