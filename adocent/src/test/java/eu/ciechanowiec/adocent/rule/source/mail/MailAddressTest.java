package eu.ciechanowiec.adocent.rule.source.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A locator names a message by its sender and its timestamp in exactly one form, with the month in
 * English or Polish and an explicit zone, and names a message sent at the same instant compared to the
 * coarser precision of the two, never guessing a zone.
 */
class MailAddressTest {

    private static final Mailbox ANNA = new Mailbox("Anna Nowak", "anna.nowak@example.com");

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Anna Nowak <anna.nowak@example.com>, 22 September 2026 14:05 +02:00|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 września 2026 14:05:31 +0200|2026-09-22T12:05:31Z|true",
            "anna.nowak@example.com, 22 September 2026 12:05 UTC|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 September 2026 12:05 GMT|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 September 2026 12:05 Z|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 September 2026 14:05 UTC+02:00|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 September 2026 14:05 GMT+0200|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 September 2026 14:05 Europe/Warsaw|2026-09-22T12:05:00Z|false",
            "anna.nowak@example.com, 22 September 2026 08:05 America/New_York|2026-09-22T12:05:00Z|false",
            "  Nowak, Anna <anna.nowak@example.com>, 1 stycznia 2027 00:00 -01:00  |2027-01-01T01:00:00Z|false"
        }
    )
    void readsTheSenderAndTheInstantALocatorNames(String locator, String instant, boolean seconds) {
        MailAddress address = MailAddress.read(locator).orElseThrow();
        assertEquals(List.of(Instant.parse(instant)), address.time().instants());
        assertEquals(seconds, address.time().seconds());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "anna.nowak@example.com, 22 September 2026 14:05", "anna.nowak@example.com, 22 September 2026 14:05 CEST",
            "anna.nowak@example.com, Tue, 22 Sep 2026 14:05:31 +0200",
            "anna.nowak@example.com, 2026-09-22T14:05:31+02:00",
            "Anna Nowak, 22 September 2026 14:05 +02:00", "22 September 2026 14:05 +02:00", "anna.nowak@example.com",
            "anna.nowak@example.com, 31 February 2026 14:05 +02:00",
            "anna.nowak@example.com, 22 September 2026 24:05 +02:00",
            "anna.nowak@example.com, 22 september 2026 14:05 +02:00",
            "anna.nowak@example.com, 02 September 2026 14:05 +02:00",
            "anna.nowak@example.com, 22 September 2026 14:05 Mars/Olympus",
            "anna.nowak@example.com, 22 September 2026 14:05 +19:00",
            "anna.nowak@example.com, 22 September 2026 14:05  +02:00",
            "anna.nowak@example.com,22 September 2026 14:05 +02:00",
            "line 2", "page 1", "anna.nowak@example.com, 22 Sep 2026 14:05 +02:00"
        }
    )
    void readsNoOtherLocator(String locator) {
        assertEquals(Optional.empty(), MailAddress.read(locator));
    }

    /*
     * Europe/Warsaw skips 02:00-03:00 on 29 March 2026 and repeats 02:00-03:00 on 25 October 2026.
     */
    @Test
    void namesNoInstantForATimeTheRegionSkipsAndBothForATimeItRepeats() {
        assertEquals(
            List.of(),
            MailAddress.read("anna.nowak@example.com, 29 March 2026 02:30 Europe/Warsaw").orElseThrow().time()
                .instants()
        );
        assertEquals(
            List.of(Instant.parse("2026-10-25T00:30:00Z"), Instant.parse("2026-10-25T01:30:00Z")),
            MailAddress.read("anna.nowak@example.com, 25 października 2026 02:30 Europe/Warsaw").orElseThrow()
                .time().instants()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "22 September 2026 14:05 +02:00|Tue, 22 Sep 2026 14:05:31 +0200|true",
            "22 September 2026 14:05:31 +02:00|Tue, 22 Sep 2026 14:05:31 +0200|true",
            "22 September 2026 14:05:30 +02:00|Tue, 22 Sep 2026 14:05:31 +0200|false",
            "22 September 2026 14:05:59 +02:00|Tue, 22 Sep 2026 14:05 +0200|true",
            "22 September 2026 14:06 +02:00|Tue, 22 Sep 2026 14:05:59 +0200|false",
            "22 September 2026 14:05 UTC|Tue, 22 Sep 2026 14:05:31 +0200|false",
            "25 October 2026 02:30 Europe/Warsaw|Sun, 25 Oct 2026 02:30:00 +0100|true",
            "25 October 2026 02:30 Europe/Warsaw|Sun, 25 Oct 2026 02:30:00 +0200|true",
            "29 March 2026 02:30 Europe/Warsaw|Sun, 29 Mar 2026 03:30:00 +0200|false"
        }
    )
    void namesAMessageSentAtTheSameInstantToTheCoarserPrecision(String timestamp, String date, boolean named) {
        MailMessage message = new MailMessage(Optional.of(ANNA), SentMoment.header(date), Optional.empty(), 0, 0);
        assertEquals(named, MailAddress.read("anna.nowak@example.com, " + timestamp).orElseThrow().names(message));
    }

    @Test
    void namesNoMessageWithoutAReadableSenderOrTimestamp() {
        MailAddress address = MailAddress.read("anna.nowak@example.com, 22 September 2026 14:05 +02:00").orElseThrow();
        Optional<SentMoment> sent = SentMoment.header("Tue, 22 Sep 2026 14:05:31 +0200");
        assertFalse(address.names(new MailMessage(Optional.empty(), sent, Optional.empty(), 0, 0)));
        assertFalse(address.names(new MailMessage(Optional.of(ANNA), Optional.empty(), Optional.empty(), 0, 0)));
        assertFalse(
            address.names(
                new MailMessage(Optional.of(new Mailbox("", "piotr@example.com")), sent, Optional.empty(), 0, 0)
            )
        );
    }
}
