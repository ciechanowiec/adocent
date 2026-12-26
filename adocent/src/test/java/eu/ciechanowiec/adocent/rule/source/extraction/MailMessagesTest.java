package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.mail.MailAddress;
import eu.ciechanowiec.adocent.rule.source.mail.MailBudget;
import eu.ciechanowiec.adocent.rule.source.mail.MailFiles;
import eu.ciechanowiec.adocent.rule.source.mail.MailLayout;
import eu.ciechanowiec.adocent.rule.source.mail.MailMessage;
import eu.ciechanowiec.adocent.rule.source.mail.MailMessages;
import eu.ciechanowiec.adocent.rule.source.mail.MailPart;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A stored message is laid out as the message the file holds and then every message it encloses, each
 * with its own text as one stretch of the searched text and its sender and timestamp beside it.
 */
class MailMessagesTest {

    private static final String OFFICE = "Office <office@example.com>";

    private static final String SPACE = " ";

    @Test
    void laysOutADigestAsTheMessageItselfAndThenEachMessageItGathers() {
        MailMessages read = read(MailFiles.thread());
        assertEquals(
            List.of(
                "from Office <office@example.com> sent 25 September 2026 07:00:00 +00:00",
                "from Piotr Zielinski <piotr@example.com> sent 23 September 2026 09:10:00 +02:00",
                "from Anna Nowak <anna.nowak@example.com> sent 24 September 2026 16:45:00 +02:00"
            ),
            read.messages().stream().map(message -> message.described().in(Language.ENGLISH)).toList()
        );
        assertEquals(
            List.of(
                "Delivery schedule " + OFFICE + " Office <office@example.com> Fri, 25 Sep 2026 07:00:00 +0000",
                "Delivery schedule " + MailFiles.PIOTR + SPACE + OFFICE + " Wed, 23 Sep 2026 09:10:00 +0200 "
                    + MailFiles.CONFIRMED,
                "Delivery schedule " + MailFiles.ANNA + SPACE + OFFICE + " Thu, 24 Sep 2026 16:45:00 +0200 "
                    + MailFiles.POSTPONED
            ),
            own(read)
        );
        assertEquals(String.join(SPACE, own(read)), read.text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"8bit", "base64"})
    void laysOutAForwardedMessageAfterTheForwardInWhateverEncodingItIsCarried(String encoding) {
        MailMessages read = read(MailFiles.forward(encoding));
        assertEquals(
            List.of(
                "Delivery schedule " + MailFiles.PIOTR + SPACE + OFFICE
                    + " Thu, 24 Sep 2026 08:00:00 +0000 Forwarding the schedule from Anna.",
                "Delivery schedule " + MailFiles.ANNA + SPACE + OFFICE + " Tue, 22 Sep 2026 14:05:31 +0200 "
                    + MailFiles.FIRST + SPACE + MailFiles.SECOND + SPACE + MailFiles.FIRST + SPACE + MailFiles.SECOND
            ),
            own(read)
        );
    }

    @Test
    void keepsTheUnreadableSenderAndTimestampOfAMessageAsAbsent() {
        String silent = """
            From: Team: anna.nowak@example.com;
            Date: 31 Feb 2026 10:00 +0000
            Content-Type: application/pdf

            %PDF-1.4
            """;
        MailMessages read = read(
            MailFiles.message(OFFICE, "Fri, 25 Sep 2026 07:00:00 +0000", MailFiles.digest(List.of(silent)))
        );
        MailMessage last = read.messages().getLast();
        assertEquals(Optional.empty(), last.sender());
        assertEquals(Optional.empty(), last.sent());
        assertEquals("from an unreadable sender sent at an unreadable time", last.described().in(Language.ENGLISH));
        assertEquals("od nieczytelnego nadawcy z nieczytelną datą", last.described().in(Language.POLISH));
        assertEquals(List.of(true, true), read.messages().stream().map(MailMessage::spoken).toList());
        assertEquals("Team: anna.nowak@example.com; 31 Feb 2026 10:00 +0000", own(read).getLast());
    }

    @Test
    void listsTheFirstFiveMessagesAndCountsTheRestWhenALocatorNamesNone() {
        List<String> gathered = IntStream.rangeClosed(1, 7)
            .mapToObj(
                day -> MailFiles.message(
                    MailFiles.PIOTR, "%d Sep 2026 09:00 +0000".formatted(day), MailFiles.plain("Day.")
                )
            ).toList();
        MailMessages read = read(
            MailFiles.message(OFFICE, "Fri, 25 Sep 2026 07:00:00 +0000", MailFiles.digest(gathered))
        );
        String written = "nobody@example.com, 1 September 2026 09:00 UTC";
        assertEquals(
            Optional.of(
                "The locator \"%s\" names no message of \"p\", whose messages are ".formatted(written)
                    + "from Office <office@example.com> sent 25 September 2026 07:00:00 +00:00, "
                    + "from Piotr Zielinski <piotr@example.com> sent 1 September 2026 09:00 +00:00, "
                    + "from Piotr Zielinski <piotr@example.com> sent 2 September 2026 09:00 +00:00, "
                    + "from Piotr Zielinski <piotr@example.com> sent 3 September 2026 09:00 +00:00, "
                    + "from Piotr Zielinski <piotr@example.com> sent 4 September 2026 09:00 +00:00 and 3 more"
            ),
            read.fault(MailAddress.read(written).orElseThrow(), "Day.", written, "p").map(
                said -> said.in(Language.ENGLISH)
            )
        );
    }

    @Test
    void keepsTheMessagesOfAReadingOnlyBesideTextASearchCanRunOver() {
        MailMessages read = read(MailFiles.thread());
        assertEquals(Optional.of(read), ReadText.messaged(read).messages());
        assertEquals(Optional.of(read.text()), ReadText.messaged(read).text());
        MailMessages blank = new MailMessages(SPACE, read.messages());
        assertEquals(Optional.empty(), ReadText.messaged(blank).messages());
    }

    @Test
    void leavesAnEmptyQuoteUnassessed() {
        MailMessages read = read(MailFiles.thread());
        String written = MailFiles.PIOTR + ", 23 September 2026 09:10 +02:00";
        assertEquals(Optional.empty(), read.fault(MailAddress.read(written).orElseThrow(), "", written, "p"));
    }

    private static List<String> own(MailMessages read) {
        return read.messages().stream().map(message -> read.text().substring(message.start(), message.end())).toList();
    }

    @SneakyThrows
    private static MailMessages read(String message) {
        MailBudget budget = new MailBudget();
        return new MailLayout(budget).read(MailPart.of(message, 0, message.length(), budget));
    }
}
