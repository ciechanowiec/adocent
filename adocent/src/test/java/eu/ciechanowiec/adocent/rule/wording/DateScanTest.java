package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.regex.MatchResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What closes the year of a Polish date is found behind any amount of space.
 */
class DateScanTest {

    private static final String DATE = "15 września 2000";

    @ParameterizedTest
    @ValueSource(strings = {" ", "\t", "{nbsp}", " {nbsp}\t"})
    void findsWhatClosesAYearPastSpaceOfAnyLength(String space) {
        for (String gap : List.of(space, space.repeat(100_000 / space.length()))) {
            DateScan marked = DateScan.of(DATE + gap + "r. zawarto umowę", Language.POLISH);
            assertEquals(List.of(), marked.unmarked());
            assertEquals(List.of(), marked.worded());
            DateScan worded = DateScan.of(DATE + gap + "roku zawarto umowę", Language.POLISH);
            assertEquals(List.of(), worded.unmarked());
            assertEquals(List.of(DATE), worded.worded().stream().map(MatchResult::group).toList());
            DateScan open = DateScan.of(DATE + gap + "zawarto umowę", Language.POLISH);
            assertEquals(List.of(DATE), open.unmarked().stream().map(MatchResult::group).toList());
        }
    }
}
