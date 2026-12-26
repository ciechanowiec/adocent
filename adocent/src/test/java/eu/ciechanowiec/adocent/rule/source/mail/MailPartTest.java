package eu.ciechanowiec.adocent.rule.source.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What a stored message reads as where it is written in a way no generated message is.
 *
 * <p>The messages the fixtures cite are written the way a mail client writes one, so the readings a
 * malformed or unusual message needs are never reached through a document. They are reached here: a
 * message that is all headers and no body, a part carrying something other than text, a body written
 * in no transfer encoding at all, a body that says it is written in one and is not, a character set
 * the runtime does not know, and the lines that delimit parts, which are lines of their own rather
 * than any occurrence of the boundary.
 */
class MailPartTest {

    private static final String NOTHING = "";

    private static final String WORDING = "The retention period is 90 calendar days.";

    private static final String POLISH = "Zażółć gęślą jaźń";

    @Test
    void readsAMessageWithNoBodyAsSayingNothing() {
        assertEquals(NOTHING, read("Content-Type: text/plain\n"));
    }

    @Test
    void readsAPartCarryingSomethingOtherThanTextAsSayingNothing() {
        assertEquals(NOTHING, read("Content-Type: application/pdf\n\n%PDF-1.4\n"));
    }

    @Test
    void readsABodyWrittenInNoTransferEncodingAsItStands() {
        assertEquals(WORDING, read("Content-Type: text/plain\n\n" + WORDING));
    }

    @Test
    void readsABodyThatIsNotWhatItSaysItIsAsItStands() {
        assertEquals("A", read("Content-Type: text/plain\nContent-Transfer-Encoding: base64\n\nA"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"iso-8859-2|ISO-8859-2", "\"no such set\"|UTF-8", "x!!|UTF-8", "\"\"|UTF-8"}
    )
    void readsABodyInTheCharacterSetItDeclaresAndInUtf8WhenItDeclaresNoneTheRuntimeKnows(
        String declared, String written
    ) {
        String bytes = new String(POLISH.getBytes(Charset.forName(written)), StandardCharsets.ISO_8859_1);
        assertEquals(POLISH, read("Content-Type: text/plain; charset=" + declared + "\n\n" + bytes));
    }

    @Test
    void preservesTheDeclaredCaseOfAMultipartBoundary() {
        String boundary = "CaseSensitiveBoundary";
        String message = """
            Content-Type: multipart/alternative; boundary="%s"

            --%s
            Content-Type: text/plain

            %s
            --%s--
            """.formatted(boundary, boundary, WORDING, boundary);
        assertEquals(WORDING, read(message));
    }

    /*
     * A delimiter is a line of its own, so the boundary of an outer part that opens the boundary of an
     * inner one does not cut the inner part, and neither does the boundary written inside a line. What
     * stands before the first delimiter and after the closing one is not a part.
     */
    @Test
    void delimitsPartsOnlyByLinesOfTheirOwn() {
        String message = """
            Content-Type: multipart/mixed; boundary=b1

            This preamble is not a part.
            --b1
            Content-Type: multipart/alternative; boundary=b10

            --b10
            Content-Type: text/plain

            Inner, not --b1 cut.
            --b10--
            --b1\t\s
            Content-Type: text/plain

            Outer.
            --b1--
            This epilogue is not a part.
            """;
        assertEquals("Inner, not --b1 cut. Outer.", read(message));
    }

    @ParameterizedTest
    @ValueSource(strings = {"--open\n\nLast part.\n", "--open\r\n\r\nLast part.", "--open\n\nLast part.\n--open"})
    void endsTheLastPartOfABodyThatNeverClosesAtTheEndOfTheBody(String body) {
        assertEquals("Last part.", read("Content-Type: multipart/mixed; boundary=open\n\n" + body));
    }

    @Test
    void readsAPartWithoutHeadersAsPlainTextAndUnfoldsFoldedHeaders() {
        String message = """
            subject: First\r
             folded\r
            Subject: Second\r
            Content-Type: multipart/mixed;\r
             boundary="f"\r
            \r
            --f\r
            \r
            No headers here.\r
            --f--\r
            """;
        assertEquals("First folded No headers here.", read(message));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Soft =\nbreak.", "Soft =\r\nbreak.", "Soft = \t\r\nbreak.", "Soft =  \nbreak."})
    void dropsASoftLineBreakWithTheSpacesATransportLeftBeforeIt(String body) {
        assertEquals("Soft break.", read("Content-Transfer-Encoding: quoted-printable\n\n" + body));
    }

    @Test
    void passesOverAHeaderLineNamingNoHeader() {
        assertEquals("Kept. Body.", read("A line naming no header\nSubject: Kept.\n: no name\n\nBody."));
    }

    @Test
    void readsAMessageEnclosedInTheQuotedPrintableForm() {
        String enclosed = "From: Anna Nowak <anna.nowak@example.com>\nSubject: Inside\n\nEnclosed = read.";
        String escaped = enclosed.replace("=", "=3D").replace("\n", "=0A");
        String message = "Content-Type: multipart/mixed; boundary=q\n\n--q\nContent-Type: message/rfc822\n"
            + "Content-Transfer-Encoding: quoted-printable\n\n" + escaped + "\n--q--\n";
        assertEquals("Inside Anna Nowak <anna.nowak@example.com> Enclosed = read.", read(message));
    }

    @SneakyThrows
    private static String read(String message) {
        MailBudget budget = new MailBudget();
        return new MailLayout(budget).read(MailPart.of(message, 0, message.length(), budget)).text();
    }
}
