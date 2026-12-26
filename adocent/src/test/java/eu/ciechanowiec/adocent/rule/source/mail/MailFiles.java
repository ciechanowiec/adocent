package eu.ciechanowiec.adocent.rule.source.mail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * Stored messages written the way a mail client writes them, shaped like the messages of the installed
 * baseline of 25 September 2026 (logs/source-email-2026-09-25, written there by the Python standard
 * mail package): header lines ending in a carriage return and a line feed, a blank line, and a body.
 */
@UtilityClass
public final class MailFiles {

    /**
     * The sender of the first message and of the one postponing the delivery.
     */
    public static final String ANNA = "Anna Nowak <anna.nowak@example.com>";

    /**
     * The sender of the confirmation and of the forward.
     */
    public static final String PIOTR = "Piotr Zielinski <piotr@example.com>";

    /**
     * What the first message says.
     */
    public static final String FIRST = "The first delivery arrives on 30 September 2026.";

    /**
     * What the first message goes on to say.
     */
    public static final String SECOND = "The second delivery follows two weeks later.";

    /**
     * What the confirmation says.
     */
    public static final String CONFIRMED = "We confirm the first delivery date.";

    /**
     * What the last message of the digest says.
     */
    public static final String POSTPONED = "The second delivery is postponed by one week.";

    /**
     * The archive path the messages of the tests are kept under, without a suffix.
     */
    static final String PATH = ".adocent/resources/sources/thread";

    private static final String BREAK = "\r\n";

    /**
     * Writes one message with the headers that address it and a body of its own.
     *
     * @param from the value of the {@code From} header
     * @param date the value of the {@code Date} header
     * @param body the headers of the body and the body, as the message writes them after its own
     * @return the message
     */
    public static String message(String from, String date, String body) {
        return "From: " + from + BREAK + "To: Office <office@example.com>" + BREAK + "Date: " + date + BREAK
            + "Subject: Delivery schedule" + BREAK + "MIME-Version: 1.0" + BREAK + body;
    }

    /**
     * Writes a body of plain text.
     *
     * @param text the text
     * @return the headers of the body, a blank line and the text
     */
    public static String plain(String text) {
        return "Content-Type: text/plain; charset=\"utf-8\"" + BREAK + BREAK + text + BREAK;
    }

    /**
     * Writes a digest gathering whole messages, each a part declaring no type.
     *
     * @param messages the messages
     * @return the headers of the body, a blank line and the parts
     */
    public static String digest(List<String> messages) {
        return "Content-Type: multipart/digest; boundary=\"digest-1\"" + BREAK + BREAK
            + messages.stream().map(message -> "--digest-1" + BREAK + BREAK + message + BREAK).collect(
                Collectors.joining()
            )
            + "--digest-1--" + BREAK;
    }

    /**
     * Writes the first message: two alternative bodies, a quoted-printable one and a base64 one.
     *
     * @return the message
     */
    public static String single() {
        String markup = "<html><body><p>" + FIRST + "</p><p>" + SECOND + "</p></body></html>";
        return message(
            ANNA, "Tue, 22 Sep 2026 14:05:31 +0200",
            "Content-Type: multipart/alternative; boundary=\"alt-m1\"" + BREAK + BREAK + "--alt-m1" + BREAK
                + "Content-Type: text/plain; charset=\"utf-8\"" + BREAK + "Content-Transfer-Encoding: quoted-printable"
                + BREAK + BREAK + FIRST + BREAK + SECOND + BREAK + BREAK + "--alt-m1" + BREAK
                + "Content-Type: text/html; charset=\"utf-8\"" + BREAK + "Content-Transfer-Encoding: base64" + BREAK
                + BREAK + Base64.getMimeEncoder().encodeToString(markup.getBytes(StandardCharsets.UTF_8)) + BREAK
                + BREAK + "--alt-m1--" + BREAK
        );
    }

    /**
     * Writes the digest of the confirmation and of the message postponing the delivery.
     *
     * @return the message
     */
    public static String thread() {
        return message(
            "Office <office@example.com>", "Fri, 25 Sep 2026 07:00:00 +0000",
            digest(
                List.of(
                    message(PIOTR, "Wed, 23 Sep 2026 09:10:00 +0200", plain(CONFIRMED)),
                    message(ANNA, "Thu, 24 Sep 2026 16:45:00 +0200", plain(POSTPONED))
                )
            )
        );
    }

    /**
     * Writes a forward carrying the first message as an attachment of type {@code message/rfc822}.
     *
     * @param encoding the transfer encoding the attachment is written in, {@code 8bit} or {@code base64}
     * @return the message
     */
    public static String forward(String encoding) {
        String enclosed = "base64".equals(encoding)
            ? Base64.getMimeEncoder().encodeToString(single().getBytes(StandardCharsets.ISO_8859_1))
            : single();
        return message(
            PIOTR, "Thu, 24 Sep 2026 08:00:00 +0000",
            "Content-Type: multipart/mixed; boundary=\"mixed-m3\"" + BREAK + BREAK + "--mixed-m3" + BREAK
                + plain("Forwarding the schedule from Anna.") + BREAK + "--mixed-m3" + BREAK
                + "Content-Type: message/rfc822" + BREAK + "Content-Transfer-Encoding: " + encoding + BREAK
                + "Content-Disposition: attachment" + BREAK + BREAK + enclosed + BREAK + "--mixed-m3--" + BREAK
        );
    }

    /**
     * Writes a message archived under the archive path, with the suffix given.
     *
     * @param root    the directory the project lies in
     * @param suffix  the suffix of the file, dot included
     * @param message the message, one byte to a character
     * @return the archive path the message was written under
     */
    @SneakyThrows
    public static String written(Path root, String suffix, String message) {
        Path archive = root.resolve(PATH + suffix);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, message, StandardCharsets.ISO_8859_1);
        return PATH + suffix;
    }
}
