package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the source rules raise about a locator of a mail message.
 */
public enum SourceMailMessage implements FindingWording {

    /**
     * A locator naming a message the file lacks, with its messages.
     */
    MESSAGE_NONE("message.source.quoteLocated.noMessage"),

    /**
     * A quote absent from the named message and from any one message.
     */
    MESSAGE_SCATTERED("message.source.quoteLocated.messageNowhere"),

    /**
     * A quote standing in another message than the locator names, with that message.
     */
    MESSAGE_ELSEWHERE("message.source.quoteLocated.message"),

    /**
     * A quote standing in other messages than the locator names, with those messages.
     */
    MESSAGES_ELSEWHERE("message.source.quoteLocated.messages"),

    /**
     * A message of a mail file, named by its sender and the time it was sent.
     */
    DESCRIBED("message.source.mail.described"),

    /**
     * The sender of a message whose sender cannot be read.
     */
    UNREADABLE_SENDER("message.source.mail.unreadableSender"),

    /**
     * The time of a message whose sending time cannot be read.
     */
    UNREADABLE_TIME("message.source.mail.unreadableTime"),

    /**
     * The messages listed, with the count of those left unlisted.
     */
    MORE("message.source.mail.more");

    private final String id;

    SourceMailMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
