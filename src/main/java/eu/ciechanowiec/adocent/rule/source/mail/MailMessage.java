package eu.ciechanowiec.adocent.rule.source.mail;

import eu.ciechanowiec.adocent.facts.message.SourceMailMessage;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import java.util.Optional;

/**
 * One message of an archived thread: who sent it, when, and where its own text stands.
 *
 * <p>The own text of a message is the fields that address it and the bodies it carries, and a message
 * it encloses is a message of its own whose text follows. The own text is one stretch of the text the
 * quote check searches, which is empty when the message says nothing.
 *
 * @param sender  the one sender its {@code From} header names, absent when it names no one sender
 * @param sent    when its {@code Date} header says it was sent, absent when no instant can be read
 * @param subject its decoded {@code Subject} header, absent when it writes none
 * @param start   the offset its own text starts at in the searched text
 * @param end     the offset its own text ends at, equal to the start when it has none
 */
public record MailMessage(
    Optional<Mailbox> sender, Optional<SentMoment> sent, Optional<String> subject, int start, int end
) {

    /**
     * Says whether the message has text of its own.
     *
     * @return whether its own text is not empty
     */
    public boolean spoken() {
        return this.end() > this.start();
    }

    /**
     * Names the message by its sender and its timestamp, the way a locator writes them.
     *
     * @return {@code from} the sender, then {@code sent} and the timestamp
     */
    public Worded described() {
        return Worded.of(
            SourceMailMessage.DESCRIBED,
            this.sender().map(Mailbox::described).map(Worded::fixed)
                .orElseGet(() -> Worded.of(SourceMailMessage.UNREADABLE_SENDER)),
            this.sent().<Worded>map(moment -> moment::described)
                .orElseGet(() -> Worded.of(SourceMailMessage.UNREADABLE_TIME))
        );
    }
}
