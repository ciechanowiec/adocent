package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.mail.MailBudget;
import eu.ciechanowiec.adocent.rule.source.mail.MailFiles;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The whole-file quote search reads a stored message as every message it holds, with the headers of
 * each decoded. Each test pairs a quote whose outcome that reading changed against the installed
 * baseline of 25 September 2026 (logs/source-email-2026-09-25, runs baseline-runtime-01 and 02, case
 * numbers in brackets) with a quote whose outcome it kept.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteFoundMailTest {

    private static final String EML = ".eml";

    /*
     * A forwarded message was dropped whole and is read now [030, 031, run 03 for the base64 form], and
     * the forward's own text stays found [032].
     */
    private final Language language;

    QuoteFoundMailTest(Language language) {
        this.language = language;
    }

    @Test
    void findsTheTextAndTheSenderOfAForwardedMessage(@TempDir Path root) {
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED),
            outcomes(
                root, MailFiles.written(root, EML, MailFiles.forward("8bit")),
                List.of(MailFiles.SECOND, "Anna Nowak", "Forwarding the schedule from Anna.")
            )
        );
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED),
            outcomes(
                root, MailFiles.written(root, EML, MailFiles.forward("base64")),
                List.of(MailFiles.SECOND, "Forwarding the schedule from Anna.")
            )
        );
    }

    /*
     * An encoded display name and subject were missing and are found decoded now [039, 041], the raw
     * encoded word was found and is missing now [040], and a body in its declared character set stays
     * found [042].
     */
    @Test
    void findsEncodedHeadersDecodedAndNoLongerAsWritten(@TempDir Path root) {
        String body = Base64.getMimeEncoder()
            .encodeToString("Pierwsza dostawa przyjedzie 30 września 2026.".getBytes(Charset.forName("ISO-8859-2")));
        String message = "From: =?utf-8?q?Pawe=C5=82_W=C3=B3jcik?= <pawel.wojcik@example.pl>\r\n"
            + "Date: Fri, 25 Sep 2026 10:00:00 +0200\r\nSubject: Harmonogram dostaw na =?utf-8?q?wrzesie=C5=84?=\r\n"
            + "Content-Type: text/plain; charset=\"iso-8859-2\"\r\nContent-Transfer-Encoding: base64\r\n\r\n" + body;
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.MISSING, QuoteOutcome.VERIFIED),
            outcomes(
                root, MailFiles.written(root, EML, message),
                List.of(
                    "Paweł Wójcik", "Harmonogram dostaw na wrzesień", "=?utf-8?q?Pawe=C5=82_W=C3=B3jcik?=",
                    "Pierwsza dostawa przyjedzie 30 września 2026."
                )
            )
        );
    }

    /*
     * A message gathered into a digest was read for its body alone, so its sender was missing and is
     * found now, while its text stays found and a header written with its label stays missing [02-005,
     * run 03].
     */
    @Test
    void readsADigestItemAsAMessageRatherThanAsRawText(@TempDir Path root) {
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.MISSING),
            outcomes(
                root, MailFiles.written(root, EML, MailFiles.thread()),
                List.of(MailFiles.POSTPONED, MailFiles.PIOTR, "From: " + MailFiles.PIOTR)
            )
        );
    }

    /*
     * A message nested five thousand levels deep stopped the whole run [048]. It is read as no text
     * now, so the quote is left to be verified by eye.
     */
    @Test
    void readsAMessageNestedPastTheLimitAsUnreadable(@TempDir Path root) {
        String open = IntStream.range(0, MailBudget.DEPTH * 2)
            .mapToObj(
                level -> "Content-Type: multipart/mixed; boundary=\"b%d\"\r%n\r%n--b%d\r%n".formatted(level, level)
            ).collect(Collectors.joining());
        assertEquals(
            List.of(QuoteOutcome.UNREADABLE),
            outcomes(
                root, MailFiles.written(root, EML, MailFiles.message(MailFiles.ANNA, "1 Sep 2026 09:00 +0000", open)),
                List.of(MailFiles.ANNA)
            )
        );
    }

    private List<QuoteOutcome> outcomes(Path root, String archived, List<String> quotes) {
        String claims = IntStream.range(0, quotes.size())
            .mapToObj(
                index -> "Claim %d.footnote:key%d[<<copy>>, page 1: \"+%s+\".]".formatted(
                    index, index, quotes.get(index)
                )
            ).collect(Collectors.joining("\n\n"));
        String document = """
            = Notes

            %s

            [[sources]]
            == Sources

            . [[copy,Source Copy]]_Source Copy_
            [horizontal.source-fields]
            Title:: Source copy
            Type:: Email
            Sender:: Office <office@example.com>
            Sent on:: 25 September 2026 07:00 UTC
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(claims, archived);
        return new QuoteEvidence(new SourceWorkspace(root, this.language).reading(document))
            .checks()
            .stream()
            .map(QuoteCheck::outcome)
            .toList();
    }
}
