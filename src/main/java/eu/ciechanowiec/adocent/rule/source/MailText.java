package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;

/**
 * One archived message, read for the text the quote check searches.
 *
 * <p>What a message says is its bodies, but what identifies it is the fields that address it, and an
 * author citing a message quotes either. The four addressing fields are therefore read alongside the
 * bodies, in the order a reader of the message sees them.
 *
 * <p>The file is read one byte to a character rather than as text, because the character set of a
 * message is declared inside the message, per part, under a transfer encoding that is written over
 * bytes. Reading it as text first would decode the encoding out of already-decoded characters.
 *
 * @param file the archived message to read
 */
record MailText(Path file) {

    private static final List<String> ADDRESSING = List.of("Subject", "From", "To", "Date");

    private static final String SPACE = " ";

    /**
     * Reads the text of the message.
     *
     * @return the addressing fields and the text of the bodies, joined with a space
     * @throws IOException when the message cannot be read
     */
    String read() throws IOException {
        MailPart message = new MailPart(Files.readString(this.file(), StandardCharsets.ISO_8859_1));
        StringJoiner text = new StringJoiner(SPACE);
        ADDRESSING.stream().map(message::header).forEach(value -> value.ifPresent(text::add));
        text.add(message.visible());
        return text.toString();
    }
}
