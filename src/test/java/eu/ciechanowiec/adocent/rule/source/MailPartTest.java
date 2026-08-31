package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * What a stored message reads as where it is written in a way no generated message is.
 *
 * <p>The messages the fixtures cite are written the way a mail client writes one, so the readings a
 * malformed or unusual message needs are never reached through a document. They are reached here: a
 * message that is all headers and no body, a part carrying something other than text, a body written
 * in no transfer encoding at all, and a body that says it is written in one and is not.
 */
class MailPartTest {

    private static final String NOTHING = "";

    private static final String WORDING = "The retention period is 90 calendar days.";

    @Test
    void readsAMessageWithNoBodyAsSayingNothing() {
        assertEquals(NOTHING, new MailPart("Content-Type: text/plain\n").visible());
    }

    @Test
    void readsAPartCarryingSomethingOtherThanTextAsSayingNothing() {
        assertEquals(
            NOTHING, new MailPart("Content-Type: application/pdf\n\n%PDF-1.4\n").visible()
        );
    }

    @Test
    void readsABodyWrittenInNoTransferEncodingAsItStands() {
        assertEquals(
            WORDING, new MailPart("Content-Type: text/plain\n\n" + WORDING).visible()
        );
    }

    @Test
    void readsABodyThatIsNotWhatItSaysItIsAsItStands() {
        assertEquals(
            "A",
            new MailPart("Content-Type: text/plain\nContent-Transfer-Encoding: base64\n\nA").visible()
        );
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
        assertEquals(WORDING, new MailPart(message).visible().strip());
    }
}
