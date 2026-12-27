package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the structure rules raise about numbered prose and genuine lists.
 */
public enum StructureProseMessage implements FindingWording {

    /**
     * A numbered paragraph without sentence capitalization or closing punctuation.
     */
    NUMBERED_PROSE("message.structure.numberedParagraphs.form"),

    /**
     * An introduction announcing numbered explanations instead of stating their subject.
     */
    FORWARD_INTRODUCTION("message.structure.numberedProseIntroduction.forward"),

    /**
     * A paragraph without a number in a section body of several paragraphs.
     */
    PLAIN_PARAGRAPH("message.structure.numberedParagraphs.plain"),

    /**
     * Numbered paragraphs starting a second list in one section body.
     */
    SPLIT_LIST("message.structure.numberedParagraphs.split"),

    /**
     * A genuine list item with the repairs it needs, joined by semicolons.
     */
    GENUINE_LIST("message.structure.genuineList.issues"),

    /**
     * An introduction continued by sentence items.
     */
    COMPLETE_INTRODUCTION("message.structure.genuineList.complete"),

    /**
     * An introduction ending in a colon before sentence items.
     */
    END_INTRODUCTION("message.structure.genuineList.end"),

    /**
     * A fragment list without an introduction ending in a colon.
     */
    COLON_INTRODUCTION("message.structure.genuineList.introduce"),

    /**
     * A fragment opening with a common word in uppercase.
     */
    LOWERCASE_OPENING("message.structure.genuineList.lowercase"),

    /**
     * A list item holding an explanation instead of a fragment.
     */
    EXPLANATION("message.structure.genuineList.explanation"),

    /**
     * A final fragment without its closing period.
     */
    FINAL_FRAGMENT("message.structure.genuineList.finalEnding"),

    /**
     * A fragment without its comma before the end of the whole list.
     */
    NONFINAL_FRAGMENT("message.structure.genuineList.nonfinalEnding");

    private final String id;

    StructureProseMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
