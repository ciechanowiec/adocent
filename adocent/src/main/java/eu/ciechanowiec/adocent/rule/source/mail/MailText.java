package eu.ciechanowiec.adocent.rule.source.mail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One archived message, read for the text the quote check searches and for the messages it holds.
 *
 * <p>What a message says is its bodies, but what identifies it is the fields that address it, and an
 * author citing a message quotes either. The four addressing fields are therefore read alongside the
 * bodies, in the order a reader of the message sees them, and so are those of every message the file
 * encloses, forwarded or gathered into a digest.
 *
 * <p>The file is read one byte to a character rather than as text, because the character set of a
 * message is declared inside the message, per part, under a transfer encoding that is written over
 * bytes. Reading it as text first would decode the encoding out of already-decoded characters.
 *
 * @param file the archived message to read
 */
public record MailText(Path file) {

    /**
     * Reads the messages of the file.
     *
     * @return the text of the messages with the place of each
     * @throws IOException when the message cannot be read, or asks for more than a message is read into
     */
    public MailMessages read() throws IOException {
        MailBudget budget = new MailBudget();
        budget.file(Files.size(this.file()));
        String written = Files.readString(this.file(), StandardCharsets.ISO_8859_1);
        budget.part(0);
        return new MailLayout(budget).read(MailPart.of(written, 0, written.length(), budget));
    }
}
