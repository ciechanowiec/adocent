package eu.ciechanowiec.adocent.rule.source;

import java.util.Optional;

/**
 * One message of an archived thread: who sent it, when, and where its own text stands.
 *
 * <p>The own text of a message is the fields that address it and the bodies it carries, and a message
 * it encloses is a message of its own whose text follows. The own text is one stretch of the text the
 * quote check searches, which is empty when the message says nothing.
 *
 * @param sender the one sender its {@code From} header names, absent when it names no one sender
 * @param sent   when its {@code Date} header says it was sent, absent when no instant can be read
 * @param start  the offset its own text starts at in the searched text
 * @param end    the offset its own text ends at, equal to the start when it has none
 */
record MailMessage(Optional<Mailbox> sender, Optional<SentMoment> sent, int start, int end) {

    /**
     * Says whether the message has text of its own.
     *
     * @return whether its own text is not empty
     */
    boolean spoken() {
        return this.end() > this.start();
    }

    /**
     * Names the message by its sender and its timestamp, the way a locator writes them.
     *
     * @return {@code from} the sender, then {@code sent} and the timestamp
     */
    String described() {
        return "from %s sent %s".formatted(
            this.sender().map(Mailbox::described).orElse("an unreadable sender"),
            this.sent().map(SentMoment::described).orElse("at an unreadable time")
        );
    }
}
