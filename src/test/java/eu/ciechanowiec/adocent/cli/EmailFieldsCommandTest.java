package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * The default command rejects an email entry whose sender or sending time is not that of the stored
 * message it archives, reports it at the field in the included file that wrote it, and returns to the
 * clean verdict once the field is repaired.
 */
class EmailFieldsCommandTest {

    private static final String FIELD_SEPARATOR = ":: ";

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String MESSAGE = ".adocent/resources/sources/2026-09-22-1405-gate.eml";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    private static final String SENDER = "Anna Nowak <anna.nowak@example.com>";

    /*
     * Written with line feeds alone. The controlled .gitattributes has Git store every text file
     * with line feeds, so an archive written with carriage returns would be committed as other bytes
     * than the file holds, and Source.GitPinned would read it as never pinned.
     */
    private static final String MAIL = """
        From: =?utf-8?q?Anna_Nowak?= <anna.nowak@example.com>
        Date: Tue, 22 Sep 2026 14:05:31 +0200
        Subject: Gate
        Content-Type: text/plain

        The gate is open.
        """;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|22 September 2026 14:05 +02:00|22 September 2026 12:05:31 UTC",
            "pl|22 września 2026 r. 14:05 +02:00|22 września 2026 r. 12:05:31 UTC"
        }
    )
    @SneakyThrows
    void rejectsTheFieldsTheMessageDoesNotCarryAndAcceptsTheRepairedOnes(
        String language, String sent, String repaired, @TempDir Path root
    ) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        Files.writeString(root.resolve(MESSAGE), MAIL, StandardCharsets.ISO_8859_1);
        String mailed = mailed(original, language, sent);
        String senderField = new SourceNotation(language).field("Sender");
        QuoteLocatedCommandTest.committed(root, included, mailed);
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        String bob = "Bob <bob@example.com>";
        QuoteLocatedCommandTest.committed(
            root, included, mailed.replace(senderField + FIELD_SEPARATOR + SENDER, senderField + FIELD_SEPARATOR + bob)
        );
        assertAt(
            QuoteLocatedCommandTest.lint(run, language), mailed, senderField + FIELD_SEPARATOR,
            new SourceNotation(language).said(SourceMessage.SENDER_DIFFERS, senderField, bob, MESSAGE, SENDER)
        );
        String sentField = new SourceNotation(language).field("Sent on");
        String late = sent.replace("14:05", "14:06");
        QuoteLocatedCommandTest.committed(
            root, included, mailed.replace(sentField + FIELD_SEPARATOR + sent, sentField + FIELD_SEPARATOR + late)
        );
        assertAt(
            QuoteLocatedCommandTest.lint(run, language), mailed, sentField + FIELD_SEPARATOR,
            new SourceNotation(language).said(
                SourceMessage.SENT_DIFFERS, sentField, late, MESSAGE,
                "en".equals(language) ? "22 September 2026 14:05:31 +02:00" : "22 września 2026 r. 14:05:31 +02:00"
            )
        );
        QuoteLocatedCommandTest.committed(
            root, included, mailed.replace(sentField + FIELD_SEPARATOR + sent, sentField + FIELD_SEPARATOR + repaired)
        );
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        Files.delete(root.resolve(MESSAGE));
        QuoteLocatedCommandTest.committed(root, included, original);
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
    }

    private static String mailed(String original, String language, String sent) {
        SourceNotation notation = new SourceNotation(language);
        return original.replace(ARCHIVE, MESSAGE).replace(recorded(original), digest())
            .replace(notation.citation(ITEM), notation.item(ITEM, "page 1"))
            .replace(
                notation.fields("Type:: Report\n"),
                notation.fields("Type:: Email\nSender:: " + SENDER + "\nSent on:: " + sent + "\n")
            );
    }

    private static void assertAt(Outcome outcome, String mailed, String field, String message) {
        JsonNode finding = QuoteLocatedCommandTest.single(outcome);
        assertEquals("Source.EmailFields", finding.get("rule").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        List<String> lines = mailed.lines().toList();
        long number = lines.stream().takeWhile(line -> !line.startsWith(field)).count() + 1;
        assertEquals(number, finding.get("line").asLong());
        assertEquals(1, finding.get("column").asInt());
        assertEquals(message, finding.get("message").asString());
    }

    /*
     * The digest the entry records for the text archive it starts with.
     */
    private static String recorded(String entry) {
        String recorded = entry.lines().filter(line -> line.startsWith("SHA-256::")).findFirst().orElseThrow();
        return recorded.substring(recorded.indexOf("`+") + 2, recorded.indexOf("+`"));
    }

    @SneakyThrows
    private static String digest() {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(MAIL.getBytes(StandardCharsets.ISO_8859_1))
        );
    }
}
