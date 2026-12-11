package eu.ciechanowiec.adocent.rule.source.mail;

import java.nio.charset.Charset;
import java.util.Optional;

/**
 * A character set a message names for some of its bytes.
 *
 * <p>The name is written by whoever wrote the message, so it may be a name the runtime does not
 * know or not a legal name at all. Either way it names no character set this reading can use, which
 * is an answer rather than a failure: the reader of the name falls back as the message allows.
 *
 * @param name the name as the message writes it
 */
record MailCharset(String name) {

    /**
     * Gives the character set the name names.
     *
     * @return the character set, absent when the runtime knows none of that name or the name is not
     *         a legal one
     */
    Optional<Charset> charset() {
        try {
            return Optional.of(Charset.forName(this.name()));
        } catch (IllegalArgumentException _) {
            return Optional.empty();
        }
    }
}
