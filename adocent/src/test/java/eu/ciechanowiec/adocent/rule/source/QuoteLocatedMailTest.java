package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceMailMessage;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.mail.MailFiles;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A message locator of a quote found in an archived stored message must name a message of the thread
 * whose own text carries the quote, and a locator naming no message is reported only when the sender
 * it names occurs nowhere in the thread. Every other locator, format and outcome is left to the rules
 * that already own it.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteLocatedMailTest {

    private static final String OPENING = "The delivery is postponed.footnote:mail[<<mail>>, ";

    private static final String EML = ".eml";

    private static final String ANNA = "Anna Nowak <anna.nowak@example.com>";

    private static final String PIOTR = "Piotr Zielinski <piotr@example.com>";

    private static final String OFFICE = "Office <office@example.com>";

    private static final String EARLY = "Early note.";

    private static final String LATE = "Late note.";

    private final Language language;

    QuoteLocatedMailTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Anna Nowak <anna.nowak@example.com>, 24 September 2026 16:45 +02:00",
            "anna.nowak@example.com, 24 września 2026 14:45 UTC",
            "anna.nowak@EXAMPLE.com, 24 September 2026 16:45:00 Europe/Warsaw",
            "\"Anna Nowak\" <anna.nowak@example.com>, 24 September 2026 10:45 America/New_York",
            "anna.nowak@example.com, 24 September 2026 16:45 +0200",
            "anna.nowak@example.com, 24 September 2026 14:45 Z",
            "piotr@example.com, 23 September 2026 09:10", "piotr@example.com, 23 September 2026 09:10 CEST",
            "piotr@example.com, Wed, 23 Sep 2026 09:10:00 +0200", "piotr@example.com, 2026-09-23T09:10:00+02:00",
            "Piotr Zielinski, 23 September 2026 09:10 +02:00", "piotr@example.com, 23 Sept 2026 09:10 +02:00",
            "line 1", "page 1", "piotr@example.com", "23 September 2026 09:10 +02:00"
        }
    )
    void acceptsTheMessageCarryingTheQuoteAndLeavesOtherLocatorsUnread(String locator, @TempDir Path root) {
        assertEquals(
            List.of(), findings(root, MailFiles.written(root, EML, MailFiles.thread()), locator, MailFiles.POSTPONED)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "piotr@example.com, 23 September 2026 09:10 +02:00",
            "Piotr Zielinski <piotr@example.com>, 23 września 2026 07:10 UTC",
            "piotr@EXAMPLE.COM, 23 September 2026 09:10:00 Europe/Warsaw",
            "office@example.com, 25 September 2026 07:00 Z"
        }
    )
    void rejectsAMessageThatDoesNotCarryTheQuoteAndNamesTheMessageThatDoes(String locator, @TempDir Path root) {
        String path = MailFiles.written(root, EML, MailFiles.thread());
        List<Finding> found = findings(root, path, locator, MailFiles.POSTPONED);
        assertEquals(1, found.size());
        assertEquals(
            this.elsewhere(locator, path, SourceSaid.message(ANNA, "24 Sep 2026 16:45:00 +0200")),
            found.getFirst().message()
        );
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(OPENING.length() + 1, found.getFirst().span().startColumn());
        assertEquals(OPENING.length() + locator.length(), found.getFirst().span().endColumn());
    }

    @Test
    void namesEveryOtherMessageCarryingTheQuoteOrSaysNoOneCarriesItWhole(@TempDir Path root) {
        String path = MailFiles.written(root, EML, MailFiles.thread());
        String office = "office@example.com, 25 September 2026 07:00 UTC";
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceMailMessage.MESSAGES_ELSEWHERE, office, path, SourceSaid.listed(
                        SourceSaid.message(PIOTR, "23 Sep 2026 09:10:00 +0200"),
                        SourceSaid.message(ANNA, "24 Sep 2026 16:45:00 +0200")
                    )
                )
            ),
            messages(findings(root, path, office, "+0200"))
        );
        String piotr = "piotr@example.com, 23 September 2026 09:10 +02:00";
        assertEquals(
            List.of(
                SourceSaid.said(this.language, SourceMailMessage.MESSAGE_SCATTERED, piotr, path)
            ),
            messages(findings(root, path, piotr, MailFiles.CONFIRMED + " Delivery schedule"))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"nobody@example.com", "Nobody Here <nobody@example.com>", "piotr@example.org"})
    void rejectsALocatorNamingASenderTheThreadNeverMentions(String sender, @TempDir Path root) {
        String path = MailFiles.written(root, EML, MailFiles.thread());
        String locator = sender + ", 23 September 2026 09:10 +02:00";
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceMailMessage.MESSAGE_NONE, locator, path, SourceSaid.listed(
                        SourceSaid.message(OFFICE, "25 Sep 2026 07:00:00 +0000"),
                        SourceSaid.message(PIOTR, "23 Sep 2026 09:10:00 +0200"),
                        SourceSaid.message(ANNA, "24 Sep 2026 16:45:00 +0200")
                    )
                )
            ),
            messages(findings(root, path, locator, MailFiles.POSTPONED))
        );
    }

    /*
     * A sender the thread mentions may have sent a message the thread holds only as history quoted in
     * another, so a locator naming such a sender at a time no message was sent is not assessed.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "piotr@example.com, 23 September 2026 09:11 +02:00",
            "Peter Zielinski <piotr@example.com>, 23 September 2026 09:10 +02:00",
            "anna.nowak@example.com, 22 September 2026 14:05 +02:00",
            "office@example.com, 25 September 2026 07:00 +02:00",
            "Piotr@Example.com, 23 September 2026 09:10 +02:00",
            "Anna Nowak <nobody@example.com>, 1 June 2026 09:00 UTC"
        }
    )
    void leavesALocatorNamingAMentionedSenderAtNoMessageUnassessed(String locator, @TempDir Path root) {
        assertEquals(
            List.of(), findings(root, MailFiles.written(root, EML, MailFiles.thread()), locator, MailFiles.POSTPONED)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Anna Nowak <anna.nowak@example.com>, 22 September 2026 14:05 +02:00",
            "Piotr Zielinski <piotr@example.com>, 23 September 2026 09:10 +02:00"
        }
    )
    void leavesHistoryQuotedInAReplyToTheReplyThatCarriesIt(String locator, @TempDir Path root) {
        String reply = MailFiles.message(
            MailFiles.PIOTR, "Wed, 23 Sep 2026 09:10:00 +0200",
            MailFiles.plain(
                MailFiles.CONFIRMED + "\r\n\r\nOn Tue, 22 Sep 2026 at 14:05, " + MailFiles.ANNA + " wrote:\r\n> "
                    + MailFiles.FIRST
            )
        );
        assertEquals(List.of(), findings(root, MailFiles.written(root, EML, reply), locator, MailFiles.FIRST));
    }

    /*
     * History quoted the way some clients quote it names the sender by the display name alone, so a
     * locator naming that sender by the same name is not assessed although the address occurs nowhere.
     */
    @Test
    void leavesHistoryNamingTheSenderByNameAloneUnassessed(@TempDir Path root) {
        String reply = MailFiles.message(
            MailFiles.PIOTR, "Wed, 23 Sep 2026 09:10:00 +0200",
            MailFiles.plain(
                MailFiles.CONFIRMED + "\r\n\r\n-----Original Message-----\r\nFrom: Anna Nowak\r\n"
                    + "Sent: Tuesday, 22 September 2026 14:05\r\n\r\n" + MailFiles.FIRST
            )
        );
        String path = MailFiles.written(root, EML, reply);
        assertEquals(
            List.of(), findings(
                root, path, "Anna Nowak <anna@example.org>, 22 September 2026 14:05 +02:00", MailFiles.FIRST
            )
        );
        assertEquals(
            1, findings(root, path, "anna@example.org, 22 September 2026 14:05 +02:00", MailFiles.FIRST).size()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "8bit|piotr@example.com, 24 September 2026 08:00 UTC|The second delivery follows two weeks later.",
            "base64|piotr@example.com, 24 September 2026 08:00 UTC|The second delivery follows two weeks later.",
            "8bit|anna.nowak@example.com, 22 September 2026 14:05 +02:00|Forwarding the schedule from Anna.",
            "base64|anna.nowak@example.com, 22 September 2026 12:05:31 UTC|Forwarding the schedule from Anna."
        }
    )
    void tellsAForwardFromTheMessageItForwards(String encoding, String locator, String quote, @TempDir Path root) {
        String path = MailFiles.written(root, EML, MailFiles.forward(encoding));
        Worded place = MailFiles.SECOND.equals(quote)
            ? SourceSaid.message(ANNA, "22 Sep 2026 14:05:31 +0200")
            : SourceSaid.message(PIOTR, "24 Sep 2026 08:00:00 +0000");
        assertEquals(
            List.of(this.elsewhere(locator, path, place)), messages(findings(root, path, locator, quote))
        );
    }

    @Test
    void tellsAForwardOfAForwardFromEachMessageItEncloses(@TempDir Path root) {
        String twice = MailFiles.message(
            OFFICE, "Fri, 25 Sep 2026 07:00:00 +0000",
            "Content-Type: message/rfc822\r\n\r\n" + MailFiles.forward("base64")
        );
        String path = MailFiles.written(root, EML, twice);
        String office = "office@example.com, 25 September 2026 07:00 UTC";
        assertEquals(
            List.of(this.elsewhere(office, path, SourceSaid.message(ANNA, "22 Sep 2026 14:05:31 +0200"))),
            messages(findings(root, path, office, MailFiles.SECOND))
        );
        assertEquals(
            List.of(), findings(root, path, "anna.nowak@example.com, 22 September 2026 14:05 +02:00", MailFiles.SECOND)
        );
    }

    /*
     * Two messages of one sender in the same minute are told apart by their seconds, and a locator
     * written to the minute names both.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"14:05:10|1", "14:05|0", "14:05:31|0", "12:05:31 UTC|0", "12:05:10 UTC|1"}
    )
    void tellsTwoMessagesOfOneMinuteApartByTheirSeconds(String time, int count, @TempDir Path root) {
        String thread = gathered("Tue, 22 Sep 2026 14:05:10 +0200", "Tue, 22 Sep 2026 14:05:31 +0200");
        String locator = "anna.nowak@example.com, 22 September 2026 " + (time.contains("UTC") ? time : time
            + " +02:00");
        List<Finding> found = findings(root, MailFiles.written(root, EML, thread), locator, LATE);
        assertEquals(count, found.size());
    }

    /*
     * Europe/Warsaw repeats 02:00-03:00 on 25 October 2026, so a local time then names both messages,
     * and skips 02:00-03:00 on 29 March 2026, so a local time then names none rather than the hour after.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "25 Oct 2026 02:30:00 +0200;25 Oct 2026 02:30:00 +0100|25 October 2026 02:30 Europe/Warsaw|0",
            "25 Oct 2026 02:30:00 +0200;25 Oct 2026 02:30:00 +0100|25 October 2026 02:30 +02:00|1",
            "29 Mar 2026 03:30:00 +0200;29 Mar 2026 04:30:00 +0200|29 March 2026 02:30 Europe/Warsaw|0",
            "29 Mar 2026 03:30:00 +0200;29 Mar 2026 04:30:00 +0200|29 March 2026 03:30 Europe/Warsaw|1"
        }
    )
    void namesBothRepeatedTimesAndNoSkippedTime(String dates, String timestamp, int count, @TempDir Path root) {
        String[] sent = dates.split(";", -1);
        String path = MailFiles.written(root, EML, gathered(sent[0], sent[1]));
        assertEquals(count, findings(root, path, "anna.nowak@example.com, " + timestamp, LATE).size());
    }

    @Test
    void leavesAQuoteMissingFromTheThreadAndEveryOtherFormatToTheirOwnRules(@TempDir Path root) {
        String locator = "piotr@example.com, 23 September 2026 09:10 +02:00";
        assertEquals(
            List.of(), findings(root, MailFiles.written(root, EML, MailFiles.thread()), locator, "Not in the thread.")
        );
        assertEquals(
            List.of(), findings(
                root, MailFiles.written(root, ".mbox", MailFiles.thread()), locator, MailFiles.POSTPONED
            )
        );
        assertEquals(
            List.of(), findings(root, MailFiles.written(root, ".txt", MailFiles.thread()), locator, MailFiles.POSTPONED)
        );
        assertEquals(
            List.of(), findings(
                root, MailFiles.written(root, ".EML.bak", MailFiles.thread()), locator, MailFiles.POSTPONED
            )
        );
    }

    private static String gathered(String early, String late) {
        return MailFiles.message(
            OFFICE, "Fri, 25 Sep 2026 07:00:00 +0000",
            MailFiles.digest(
                List.of(
                    MailFiles.message(MailFiles.ANNA, early, MailFiles.plain(EARLY)),
                    MailFiles.message(MailFiles.ANNA, late, MailFiles.plain(LATE))
                )
            )
        );
    }

    private List<Finding> findings(Path root, String path, String locator, String quote) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(document(path, locator, quote));
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    private static List<String> messages(List<Finding> found) {
        return found.stream().map(Finding::message).toList();
    }

    private static String document(String archived, String locator, String quote) {
        return """
            = Notes

            %s%s: "+%s+".]

            [[sources]]
            == Sources

            . [[mail,Delivery Thread]]_Delivery Thread_
            [horizontal.source-fields]
            Title:: Delivery thread
            Type:: Email
            Sender:: Office <office@example.com>
            Sent on:: 25 September 2026 07:00 UTC
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(OPENING, locator, quote, archived);
    }

    private String elsewhere(String locator, String path, Worded place) {
        return SourceSaid.said(this.language, SourceMailMessage.MESSAGE_ELSEWHERE, locator, path, place);
    }
}
