package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the readability rules raise.
 */
public enum ReadabilityMessage implements FindingWording {

    /**
     * A sentence longer than the cap in words.
     */
    LONG_SENTENCE("message.readability.sentenceLength.words"),

    /**
     * A paragraph holding more sentences than the cap.
     */
    MANY_SENTENCES("message.readability.paragraphSentences.sentences"),

    /**
     * More sentences in a row opening with one word than the cap.
     */
    OPENER_RUN("message.readability.openerRuns.run"),

    /**
     * A sentence stacking more nouns built from verbs than the cap.
     */
    NOMINALIZATIONS("message.readability.nominalizationDensity.nouns"),

    /**
     * A paragraph among those raising the readability index above the cap.
     */
    INDEX("message.readability.index.paragraph"),

    /**
     * A sentence more abstract on average than the cap.
     */
    ABSTRACTNESS("message.readability.concreteVocabulary.abstractness"),

    /**
     * A paragraph among the longest when paragraphs exceed the cap on average.
     */
    LONG_PARAGRAPH("message.readability.paragraphLength.words");

    private final String id;

    ReadabilityMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
