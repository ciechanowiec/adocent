package eu.ciechanowiec.adocent.rule.source.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A {@code Date} header gives the instant a message was sent, in the offset and to the precision it
 * writes, and a header whose date the standard does not define or the calendar does not have gives
 * none.
 */
class SentMomentTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Tue, 22 Sep 2026 14:05:31 +0200|2026-09-22T12:05:31Z|22 September 2026 14:05:31 +02:00",
            "22 Sep 2026 14:05 +0200|2026-09-22T12:05:00Z|22 September 2026 14:05 +02:00",
            "tue , 22 SEP 2026 14:05:31 GMT|2026-09-22T14:05:31Z|22 September 2026 14:05:31 +00:00",
            "Thu, 24 Sep 2026 08:00:00 -0000|2026-09-24T08:00:00Z|24 September 2026 08:00:00 +00:00",
            "Thu, 24 Sep 2026 08:00:00 UT (Coordinated Universal Time)|2026-09-24T08:00:00Z|"
                + "24 September 2026 08:00:00 +00:00",
            "Mon, 5 Jan 26 9:00:00 EST|2026-01-05T14:00:00Z|5 January 2026 09:00:00 -05:00",
            "Mon, 5 Jan 99 9:00:00 PDT|1999-01-05T16:00:00Z|5 January 1999 09:00:00 -07:00",
            "5 Jan 126 09:00 CST|2026-01-05T15:00:00Z|5 January 2026 09:00 -06:00",
            "5 Jan 2026 09:00 +0530|2026-01-05T03:30:00Z|5 January 2026 09:00 +05:30",
            "5 Jan 2026 09:00 -0330|2026-01-05T12:30:00Z|5 January 2026 09:00 -03:30"
        }
    )
    void readsTheInstantAndHowTheHeaderWritesIt(String header, String instant, String described) {
        SentMoment moment = SentMoment.header(header).orElseThrow();
        assertEquals(Instant.parse(instant), moment.instant());
        assertEquals(described, moment.described(Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Tue, 31 Feb 2026 14:05:31 +0200", "Tue, 22 Sep 2026 24:05:31 +0200", "Tue, 22 Sep 2026 14:05:60 +0200",
            "Tue, 22 Sep 2026 14:05:31 +9900", "Tue, 22 Sep 2026 14:05:31 A", "Tue, 22 Sep 2026 14:05:31 Z",
            "Tue, 22 Sep 2026 14:05:31 CEST", "Tue, 22 Sep 2026 14:05:31", "2026-09-22T14:05:31+02:00",
            "Tue, 22 September 2026 14:05:31 +0200", "yesterday", "", "Tue, 22 Sep 2026 14:05:31 +0260"
        }
    )
    void readsNoInstantFromADateItCannotPlace(String header) {
        assertEquals(Optional.empty(), SentMoment.header(header));
    }

    @Test
    void describesTheTimeInPolishWithTheGenitiveMonthAndTheYearMarker() {
        assertEquals(
            "22 września 2026 r. 14:05:31 +02:00",
            SentMoment.header("Tue, 22 Sep 2026 14:05:31 +0200").orElseThrow().described(Language.POLISH)
        );
    }
}
