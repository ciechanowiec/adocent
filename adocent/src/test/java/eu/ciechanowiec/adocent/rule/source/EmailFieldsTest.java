package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.mail.MailFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * An email entry archived as a stored message records the sender and the sending time of the message
 * the file holds: the address with its domain in any letter case, a display name only when both write
 * one, and the instant its own notation names, to the coarser precision. Nothing unreadable on either
 * side is compared, and no zone is guessed.
 */
class EmailFieldsTest {

    private static final String EML = ".eml";

    private static final String NOT_SENDER = "The \"Sender\" value \"%s\" is not the sender of \"%s\", which is %s";

    private static final String NOT_SENT = "The \"Sent on\" value \"%s\" is not when \"%s\" was sent, which is %s";

    private static final String ANNA_WHEN = "22 September 2026 14:05:31 +02:00";

    private static final String ENTRY = "entry.adoc";

    private static final int SENDER_LINE = 10;

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Anna Nowak <anna.nowak@example.com>|22 September 2026 14:05:31 +02:00",
            "anna.nowak@example.com|22 September 2026 14:05 +02:00",
            "anna.nowak@EXAMPLE.COM|22 September 2026 12:05:31 UTC",
            "\"Anna Nowak\" <anna.nowak@example.com>|22 September 2026 14:05 Europe/Warsaw",
            "Anna Nowak <anna.nowak@example.com>|22 September 2026 08:05 America/New_York",
            "Anna Nowak <anna.nowak@example.com>|22 September 2026 12:05 Z",
            "Anna Nowak <anna.nowak@example.com>|22 September 2026 14:05+02:00",
            "Anna Nowak <anna.nowak@example.com>|22 September 2026 14:05 GMT+0200",
            "Anna Nowak <anna.nowak@example.com>|23 September 2026 14:05 CEST",
            "Anna Nowak <anna.nowak@example.com>|23 September 2026 14:05 Mars/Olympus",
            "Anna Nowak <anna.nowak@example.com>|29 March 2026 02:30 Europe/Warsaw",
            "Anna Nowak <anna.nowak@example.com>|23 September 2026 14:05",
            "Anna Nowak <anna.nowak@example.com>|23 września 2026 r. 14:05 +02:00",
            "Anna  Nowak <anna.nowak@example.com>|22 September 2026 14:05 +02:00",
            "unknown|unknown", "bob@example|unknown", "Bob<bob@example.com>|unknown"
        }
    )
    void acceptsTheSenderAndTimeOfTheMessageAndLeavesWhatItCannotReadUnassessed(
        String sender, String sent
    ) {
        String path = MailFiles.written(this.root, EML, MailFiles.single());
        assertEquals(List.of(), findings(this.root, Language.ENGLISH, entry(sender, sent, path)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "bob@example.com", "Anna.Nowak@example.com", "Anne Novak <anna.nowak@example.com>",
            "Anna Nowak <anna.nowak@example.org>"
        }
    )
    void rejectsAnotherAddressOrDisplayNameAndNamesTheSender(String sender) {
        String path = MailFiles.written(this.root, EML, MailFiles.single());
        List<Finding> found = findings(this.root, Language.ENGLISH, entry(sender, ANNA_WHEN, path));
        assertEquals(
            List.of(NOT_SENDER.formatted(sender, path, MailFiles.ANNA)), found.stream().map(Finding::message).toList()
        );
        assertEquals(SENDER_LINE, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "23 September 2026 14:05:31 +02:00", "22 September 2026 14:05 UTC", "22 September 2026 14:05:12 +02:00",
            "22 September 2026 14:06 +02:00", "22 September 2026 14:05 Europe/London"
        }
    )
    void rejectsAnotherInstantAndNamesWhenTheMessageWasSent(String sent) {
        String path = MailFiles.written(this.root, EML, MailFiles.single());
        List<Finding> found = findings(this.root, Language.ENGLISH, entry(MailFiles.ANNA, sent, path));
        assertEquals(
            List.of(NOT_SENT.formatted(sent, path, ANNA_WHEN)), found.stream().map(Finding::message).toList()
        );
        assertEquals(SENDER_LINE + 1, found.getFirst().span().startLine());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Anna Nowak <anna.nowak@example.com>|22 września 2026 r. 14:05:31 +02:00|true",
            "anna.nowak@example.com|22 września 2026 r. 12:05 UTC|true",
            "anna.nowak@example.com|22 września 2026 roku 14:05 Europe/Warsaw|true",
            "anna.nowak@example.com|22 September 2026 14:05 +02:00|true",
            "anna.nowak@example.com|23 września 2026 r. 14:05 +02:00|false",
            "anna.nowak@example.com|22 września 2026 r. 14:05:30 +02:00|false"
        }
    )
    void readsThePolishNotationOfAPolishDocument(String sender, String sent, boolean agrees) {
        String path = MailFiles.written(this.root, EML, MailFiles.single());
        List<String> expected = agrees ? List.of() : List.of(
            "Pole \"Wysłano\" podaje \"%s\", ale wiadomość \"%s\" wysłano 22 września 2026 r. 14:05:31 +02:00"
                .formatted(sent, path)
        );
        assertEquals(
            expected,
            findings(this.root, Language.POLISH, entry(sender, sent, path)).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "anna.nowak@example.com|Anna Nowak <anna.nowak@example.com>|Tue, 22 Sep 2026 14:05 +0200"
                + "|22 September 2026 14:05:59 +02:00",
            "anna.nowak@example.com|Anne <anna.nowak@example.com>|Tue, 22 Sep 2026 14:05 +0200"
                + "|22 September 2026 14:05 +02:00",
            "=?utf-8?q?Pawe=C5=82_W=C3=B3jcik?= <pawel.wojcik@example.pl>|Paweł Wójcik <pawel.wojcik@example.pl>"
                + "|Fri, 25 Sep 2026 10:00:00 +0200|25 September 2026 10:00 +02:00",
            "Anna Nowak <anna.nowak@example.com>|anna.nowak@example.com|Sun, 25 Oct 2026 02:30:00 +0100"
                + "|25 October 2026 02:30 Europe/Warsaw",
            "Anna Nowak <anna.nowak@example.com>|anna.nowak@example.com|Sun, 25 Oct 2026 02:30:00 +0200"
                + "|25 October 2026 02:30 Europe/Warsaw",
            "Anna Nowak <anna.nowak@example.com>|anna.nowak@example.com|Tue, 22 Sep 26 12:05:31 GMT"
                + "|22 September 2026 14:05 +02:00"
        }
    )
    void comparesTheNameOnlyWhenBothWriteOneAndTheTimeToTheCoarserPrecision(
        String from, String sender, String date, String sent
    ) {
        String path = this.sent(from, date);
        assertEquals(List.of(), findings(this.root, Language.ENGLISH, entry(sender, sent, path)));
    }

    @Test
    void namesTheAcceptedSenderWhenTheQuotedDisplayNameHasAnotherWordOrder() {
        String path = this.sent("\"Doe, Jane\" <jane.doe@example.com>", "Tue, 22 Sep 2026 14:05:31 +0200");
        String written = "Jane Doe <jane.doe@example.com>";
        String expected = "Doe, Jane <jane.doe@example.com>";
        assertEquals(
            List.of(NOT_SENDER.formatted(written, path, expected)),
            findings(this.root, Language.ENGLISH, entry(written, ANNA_WHEN, path))
                .stream().map(Finding::message).toList()
        );
        assertEquals(List.of(), findings(this.root, Language.ENGLISH, entry(expected, ANNA_WHEN, path)));
    }

    @Test
    void namesTheDecodedDisplayNameOfTheSender() {
        String path = MailFiles.written(
            this.root, EML, MailFiles.message(
                "=?utf-8?q?Pawe=C5=82_W=C3=B3jcik?= <pawel.wojcik@example.pl>", "Fri, 25 Sep 2026 10:00:00 +0200",
                MailFiles.plain(MailFiles.FIRST)
            )
        );
        String sender = "Pawel Wojcik <pawel.wojcik@example.pl>";
        assertEquals(
            List.of(NOT_SENDER.formatted(sender, path, "Paweł Wójcik <pawel.wojcik@example.pl>")),
            findings(this.root, Language.ENGLISH, entry(sender, "25 September 2026 10:00 +02:00", path))
                .stream()
                .map(Finding::message)
                .toList()
        );
    }

    @Test
    void comparesTheMessageTheFileHoldsRatherThanOneItEncloses() {
        String path = MailFiles.written(this.root, EML, MailFiles.forward("8bit"));
        assertEquals(
            List.of(),
            findings(this.root, Language.ENGLISH, entry(MailFiles.PIOTR, "24 September 2026 08:00 UTC", path))
        );
        assertEquals(
            List.of(
                NOT_SENDER.formatted(MailFiles.ANNA, path, MailFiles.PIOTR),
                NOT_SENT.formatted(ANNA_WHEN, path, "24 September 2026 08:00:00 +00:00")
            ),
            findings(this.root, Language.ENGLISH, entry(MailFiles.ANNA, ANNA_WHEN, path))
                .stream()
                .map(Finding::message)
                .toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Team: anna.nowak@example.com, piotr@example.com;|Tue, 22 Sep 2026 14:05:31 +0200|11",
            "anna.nowak@example.com, piotr@example.com|Tue, 22 Sep 2026 14:05:31 +0200|11",
            "Anna Nowak <anna.nowak@example.com>|Tue, 22 Sep 2026 14:05:31 A|10",
            "Anna Nowak <anna.nowak@example.com>|next Tuesday|10"
        }
    )
    void leavesAFieldUnassessedWhenTheMessageNamesNoOneSenderOrNoInstant(
        String from, String date, int line
    ) {
        String path = this.sent(from, date);
        String wrong = entry("bob@example.com", "1 January 2020 00:00 UTC", path);
        List<Finding> found = findings(this.root, Language.ENGLISH, wrong);
        assertEquals(List.of(line), found.stream().map(finding -> finding.span().startLine()).toList());
    }

    @Test
    void leavesAnUnreadableOrForeignArchiveUnassessed() {
        String wrong = entry("bob@example.com", "1 January 2020 00:00 UTC", MailFiles.written(this.root, EML, ""));
        assertEquals(List.of(), findings(this.root, Language.ENGLISH, wrong));
        String text = MailFiles.written(this.root, ".txt", MailFiles.single());
        assertEquals(
            List.of(), findings(this.root, Language.ENGLISH, entry("bob@example.com", "1 January 2020 00:00 UTC", text))
        );
        String report = entry(MailFiles.ANNA, ANNA_WHEN, MailFiles.written(this.root, EML, MailFiles.single()))
            .replace("Type:: Email\n", "Type:: Report\n");
        assertEquals(List.of(), findings(this.root, Language.ENGLISH, report));
    }

    @Test
    @SneakyThrows
    void placesTheFindingAtTheFieldOfAnIncludedBibliography() {
        String path = MailFiles.written(this.root, EML, MailFiles.single());
        String written = entry("bob@example.com", "23 September 2026 14:05 +02:00", path);
        Files.writeString(this.root.resolve(ENTRY), written.substring(written.indexOf(". [[")));
        String including = "= Notes\n\n[[sources]]\n== Sources\n\ninclude::entry.adoc[]\n";
        List<Finding> found = findings(this.root, Language.ENGLISH, including);
        assertEquals(2, found.size());
        assertEquals(Path.of(ENTRY), found.getFirst().span().path());
        assertEquals(List.of(5, 6), found.stream().map(finding -> finding.span().startLine()).toList());
    }

    private String sent(String from, String date) {
        return MailFiles.written(this.root, EML, MailFiles.message(from, date, MailFiles.plain(MailFiles.FIRST)));
    }

    private static String entry(String sender, String sent, String path) {
        return """
            = Notes

            [[sources]]
            == Sources

            . [[mail,Delivery Schedule]]_Delivery Schedule_
            [horizontal.source-fields]
            Title:: Delivery schedule
            Type:: Email
            Sender:: %s
            Sent on:: %s
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(sender, sent, path);
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, Language language, String text) {
        Path file = root.resolve("sources.adoc");
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new EmailFields(repository).findings(document);
    }
}
