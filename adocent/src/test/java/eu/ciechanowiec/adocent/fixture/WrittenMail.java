package eu.ciechanowiec.adocent.fixture;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import lombok.experimental.UtilityClass;

/**
 * One stored message carrying the wording twice, as text and as markup.
 *
 * <p>A message is the one archived kind whose text is assembled rather than read: the fields that
 * address it, then the bodies it carries, each decoded out of the transfer encoding it was written
 * over. The message is therefore written the way a real one is - two alternative bodies, one folded
 * with soft line breaks and one encoded whole - so that the fixture exercises the assembling rather
 * than a message simple enough to need none of it.
 */
@UtilityClass
final class WrittenMail {

    private static final String DELIMITER = "cut-here";

    private static final String BREAK = "\n";

    /**
     * Writes a stored message carrying the wording of the generated sources.
     *
     * @return the bytes of the message
     */
    static byte[] bytes() {
        return written().getBytes(StandardCharsets.ISO_8859_1);
    }

    private static String written() {
        return String.join(
            BREAK,
            "From: Registrar <registrar@example.invalid>",
            "To: Archive <archive@example.invalid>",
            "Subject: Retention of platform records",
            "Date: Mon, 15 Jun 2026 09:12:00 +0000",
            "MIME-Version: 1.0",
            "Content-Type: multipart/alternative; boundary=\"%s\"".formatted(DELIMITER),
            "",
            spoken(),
            shown(),
            "--%s--".formatted(DELIMITER),
            ""
        );
    }

    /*
     * The body written as text, folded with a soft line break in the middle of a sentence and
     * carrying one escaped byte, which is what a message written this way actually looks like.
     */
    private static String spoken() {
        return String.join(
            BREAK,
            "--%s".formatted(DELIMITER),
            "Content-Type: text/plain; charset=\"utf-8\"",
            "Content-Transfer-Encoding: quoted-printable",
            "",
            ArchivedText.LINES.getFirst(),
            "Records are retained for 90 calendar days and =",
            "then",
            ArchivedText.LINES.getLast(),
            "Reviewed =3D approved.",
            ""
        );
    }

    private static String shown() {
        return String.join(
            BREAK,
            "--%s".formatted(DELIMITER),
            "Content-Type: text/html; charset=\"utf-8\"",
            "Content-Transfer-Encoding: base64",
            "",
            Base64.getMimeEncoder().encodeToString(
                WrittenPage.markup().getBytes(StandardCharsets.UTF_8)
            ),
            ""
        );
    }
}
