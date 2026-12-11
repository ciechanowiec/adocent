package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.mail.MailFiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * An archived stored message is named after the day and minute its {@code Date} header writes, in the
 * offset the header writes them, optionally followed by a hyphenated lowercase description. The finding
 * suggests a name built from that time and the subject. A message whose time cannot be read, and a file
 * that holds no stored message, are not named.
 */
class EmailArchiveNameTest {

    private static final String SOURCES = ".adocent/resources/sources/";

    private static final String DATE = "Tue, 22 Sep 2026 14:05:31 +0200";

    private static final String SUBJECT = "Delivery delay";

    private static final String SUGGESTED = "2026-09-22-1405-delivery-delay.eml";

    private static final String ENGLISH = "The file name \"%s\" does not start with the time the message was sent; "
        + "rename the file, for example to \"%s\"";

    private static final String POLISH
        = "Nazwa pliku \"%s\" nie zaczyna się od czasu wysłania wiadomości; zmień ją, na przykład na \"%s\"";

    private static final int ARCHIVE_LINE = 12;

    private static final String ENGLISH_ENTRY = """
        = Notes

        [[sources]]
        == Sources

        . [[mail,Delivery Schedule]]_Delivery Schedule_
        [horizontal.source-fields]
        Title:: Delivery schedule
        Type:: Email
        Sender:: Anna Nowak <anna.nowak@example.com>
        Sent on:: 22 September 2026 14:05 +02:00
        Archived as:: `%s`
        SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
        """;

    private static final String POLISH_ENTRY = """
        = Notatki

        [[sources]]
        == Źródła

        . [[mail,Harmonogram dostaw]]_Harmonogram dostaw_
        [horizontal.source-fields]
        Tytuł:: Harmonogram dostaw
        Typ:: Wiadomość e-mail
        Nadawca:: Anna Nowak <anna.nowak@example.com>
        Wysłano:: 22 września 2026 r. 14:05 +02:00
        Zarchiwizowano jako:: `%s`
        SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
        """;

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|2026-09-22-1405-delivery-delay.eml", "ENGLISH|2026-09-22-1405.eml",
            "ENGLISH|2026-09-22-1405-x.eml",
            "ENGLISH|2026-09-22-1405-notice-2-from-anna.eml", "ENGLISH|2026-09-22-1405-2026.eml",
            "POLISH|2026-09-22-1405-opoznienie-dostawy.eml", "POLISH|2026-09-22-1405.eml",
            "POLISH|2026-09-22-1405-x.eml",
            "POLISH|2026-09-22-1405-pismo-2-od-anny.eml", "POLISH|2026-09-22-1405-2026.eml"
        }
    )
    void acceptsANameStartingWithTheSendingTime(Language language, String name) {
        String path = this.archived(name, mail(DATE, SUBJECT));
        assertEquals(List.of(), this.findings(language, path));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Delivery delay.eml", "ENGLISH|Re_ Fwd_ Delivery delay!!! (1).eml", "ENGLISH|delivery-delay.eml",
            "ENGLISH|2026-09-22-1406-delivery-delay.eml", "ENGLISH|2026-09-22-1205-delivery-delay.eml",
            "ENGLISH|2026-09-22-140531-delivery-delay.eml", "ENGLISH|2026-09-22-1405-Delivery-delay.eml",
            "ENGLISH|2026-09-22-1405_delivery.eml", "ENGLISH|2026-09-22-1405-.eml",
            "ENGLISH|2026-09-22-1405--delay.eml",
            "ENGLISH|2026-09-22-1405-delivery-delay.EML", "ENGLISH|20260922-1405-delivery-delay.eml",
            "POLISH|Opóźnienie dostawy.eml", "POLISH|Odp_ PD_ Opóźnienie dostawy (1).eml",
            "POLISH|opoznienie-dostawy.eml",
            "POLISH|2026-09-22-1406-opoznienie.eml", "POLISH|2026-09-22-1205-opoznienie.eml",
            "POLISH|2026-09-22-140531-opoznienie.eml", "POLISH|2026-09-22-1405-Opoznienie.eml",
            "POLISH|2026-09-22-1405-opóźnienie.eml", "POLISH|2026-09-22-1405-.eml",
            "POLISH|2026-09-22-1405--dostawy.eml",
            "POLISH|2026-09-22-1405-opoznienie.EML", "POLISH|20260922-1405-opoznienie.eml"
        }
    )
    void rejectsAnotherNameAndSuggestsOneAtTheArchiveField(Language read, String name) {
        String subject = read == Language.POLISH ? "=?utf-8?q?Op=C3=B3=C5=BAnienie_dostawy?=" : SUBJECT;
        String suggested = read == Language.POLISH ? "2026-09-22-1405-opoznienie-dostawy.eml" : SUGGESTED;
        List<Finding> found = this.findings(read, this.archived(name, mail(DATE, subject)));
        String expected = (read == Language.POLISH ? POLISH : ENGLISH).formatted(name, suggested);
        assertEquals(List.of(expected), found.stream().map(Finding::message).toList());
        assertEquals(ARCHIVE_LINE, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Tue, 22 Sep 2026 14:05:31 +0200|2026-09-22-1405",
            "Tue, 22 Sep 2026 14:05:59 +0200|2026-09-22-1405",
            "Tue, 22 Sep 2026 14:05 +0200|2026-09-22-1405",
            "Tue, 22 Sep 2026 23:59:00 -0700|2026-09-22-2359",
            "Wed, 23 Sep 2026 00:30:00 +0530|2026-09-23-0030",
            "Tue, 22 Sep 2026 12:05:31 GMT|2026-09-22-1205",
            "Tue, 22 Sep 2026 08:05:31 EDT|2026-09-22-0805",
            "Tue, 22 Sep 26 14:05:31 +0200|2026-09-22-1405",
            "1 Jan 2027 00:00:00 +0000 (UTC)|2027-01-01-0000"
        }
    )
    void readsTheTimeAsTheHeaderWritesItWithoutSecondsOrConversion(String date, String stamp) {
        for (Language language : List.of(Language.ENGLISH, Language.POLISH)) {
            assertEquals(List.of(), this.findings(language, this.archived(stamp + ".eml", mail(date, SUBJECT))));
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Delivery delay|2026-09-22-1405-delivery-delay.eml",
            "Re: Delivery delay|2026-09-22-1405-delivery-delay.eml",
            "RE: Fwd: re:FW: Delivery delay|2026-09-22-1405-delivery-delay.eml",
            "AW: WG: Lieferverzug|2026-09-22-1405-lieferverzug.eml",
            "Odp: PD: Opóźnienie dostawy - łódź|2026-09-22-1405-opoznienie-dostawy-lodz.eml",
            "ŻÓŁTA KARTKA: Łódź, Gdańsk|2026-09-22-1405-zolta-kartka-lodz-gdansk.eml",
            "!!! Delivery delay (1) !!!|2026-09-22-1405-delivery-delay-1.eml",
            "Order 2026/41 - delivery|2026-09-22-1405-order-2026-41-delivery.eml",
            "one two three four five six seven eight|2026-09-22-1405-one-two-three-four-five-six.eml",
            "Delivery: Re: schedule|2026-09-22-1405-delivery-re-schedule.eml",
            "Re:|2026-09-22-1405.eml",
            "!!!|2026-09-22-1405.eml",
            "日本語|2026-09-22-1405.eml"
        }
    )
    void suggestsTheTimeAndTheSubjectWithoutItsPrefixes(String subject, String suggested) {
        assertEquals(suggested, EmailArchiveName.suggested("2026-09-22-1405", Optional.of(subject)));
    }

    @Test
    void suggestsTheTimeAloneForAMessageWithoutASubject() {
        assertEquals("2026-09-22-1405.eml", EmailArchiveName.suggested("2026-09-22-1405", Optional.empty()));
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = {"ENGLISH", "POLISH"})
    void suggestsTheDecodedSubjectOfAnEncodedHeader(Language language) {
        String encoded = "=?utf-8?q?Odp=3A_Op=C3=B3=C5=BAnienie_dostawy?=";
        List<Finding> found = this.findings(language, this.archived("message.eml", mail(DATE, encoded)));
        assertEquals(1, found.size());
        assertEquals(
            (language == Language.POLISH ? POLISH : ENGLISH).formatted(
                "message.eml", "2026-09-22-1405-opoznienie-dostawy.eml"
            ),
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = {"ENGLISH", "POLISH"})
    void namesTheFileAfterTheMessageItHoldsRatherThanOneItEncloses(Language language) {
        String path = this.archived("2026-09-24-0800-forward.eml", MailFiles.forward("8bit"));
        assertEquals(List.of(), this.findings(language, path));
        String enclosed = this.archived("2026-09-22-1405-forward.eml", MailFiles.forward("8bit"));
        assertEquals(1, this.findings(language, enclosed).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Tue, 22 Sep 2026 14:05:31 A", "ENGLISH|next Tuesday", "ENGLISH|Tue, 31 Sep 2026 14:05:31 +0200",
            "POLISH|Tue, 22 Sep 2026 14:05:31 A", "POLISH|next Tuesday", "POLISH|Tue, 31 Sep 2026 14:05:31 +0200"
        }
    )
    void leavesAMessageWhoseTimeCannotBeReadUnnamed(Language language, String date) {
        String path = this.archived("Delivery delay (1).eml", mail(date, SUBJECT));
        assertEquals(List.of(), this.findings(language, path));
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = {"ENGLISH", "POLISH"})
    void leavesAMessageWithoutADateHeaderOrAFileWithoutAMessageUnnamed(Language language) {
        String undated = "From: Anna Nowak <anna.nowak@example.com>\r\nSubject: Delivery delay\r\n\r\nText.\r\n";
        assertEquals(List.of(), this.findings(language, this.archived("Delivery delay.eml", undated)));
        assertEquals(List.of(), this.findings(language, this.archived("empty.eml", "")));
        assertEquals(List.of(), this.findings(language, this.archived("Delivery delay.txt", mail(DATE, SUBJECT))));
        assertEquals(List.of(), this.findings(language, SOURCES + "absent.eml"));
    }

    @SneakyThrows
    private String archived(String name, String message) {
        Path archive = this.root.resolve(SOURCES + name);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, message, StandardCharsets.ISO_8859_1);
        return SOURCES + name;
    }

    private static String mail(String date, String subject) {
        return "From: Anna Nowak <anna.nowak@example.com>\r\nTo: Office <office@example.com>\r\nDate: " + date
            + "\r\nSubject: " + subject + "\r\nContent-Type: text/plain; charset=\"utf-8\"\r\n\r\n"
            + MailFiles.FIRST + "\r\n";
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String path) {
        String text = (language == Language.POLISH ? POLISH_ENTRY : ENGLISH_ENTRY).formatted(path);
        Path file = this.root.resolve("sources.adoc");
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new EmailArchiveName(repository).findings(document);
    }
}
