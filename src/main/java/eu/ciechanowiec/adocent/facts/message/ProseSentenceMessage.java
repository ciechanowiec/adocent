package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the prose rules of both languages raise about sentences and punctuation.
 */
public enum ProseSentenceMessage implements FindingWording {

    /**
     * An editing marker left in the text.
     */
    EDITING_MARKER("message.prose.annotations.marker"),

    /**
     * An action expressed by a noun with a light verb.
     */
    BURIED_VERB("message.prose.buriedVerb.action"),

    /**
     * A common word capitalized after a colon.
     */
    COLON_CAPITAL("message.prose.colonCase.capital"),

    /**
     * A paragraph that opens with a conjunction tying it to the paragraph before it.
     */
    CONJUNCTION_OPENING("message.prose.conjunctionOpening.paragraph"),

    /**
     * A paragraph that opens with so that or so as to, stating a purpose rather than a consequence.
     */
    CONJUNCTION_PURPOSE("message.prose.conjunctionOpening.purpose"),

    /**
     * An exclamation point in body text.
     */
    EXCLAMATION("message.prose.exclamation.point"),

    /**
     * Repeated terminal punctuation used for emphasis.
     */
    REPEATED_PUNCTUATION("message.prose.hyperbole.punctuation"),

    /**
     * Ordinary information set in parentheses.
     */
    PARENTHETICAL("message.prose.parentheticalInformation.aside"),

    /**
     * A paragraph that opens with a pronoun or a shorthand referring to an earlier paragraph.
     */
    REFERENCE_OPENING("message.prose.referenceOpening.paragraph"),

    /**
     * A time reference that holds only on the day of writing.
     */
    RELATIVE_TIME("message.prose.relativeTime.relative"),

    /**
     * A word repeated twice in a row.
     */
    REPEATED_WORD("message.prose.repetition.twice"),

    /**
     * A semicolon in authored prose.
     */
    SEMICOLON("message.prose.semicolons.prose"),

    /**
     * A semicolon ending a list item that a comma ends.
     */
    SEMICOLON_ITEM("message.prose.semicolons.item"),

    /**
     * A semicolon ending the final list item.
     */
    SEMICOLON_LAST_ITEM("message.prose.semicolons.lastItem"),

    /**
     * Commentary about editing a section to apply the writing guideline.
     */
    EDITING_COMMENTARY("message.prose.editingCommentary.commentary");

    private final String id;

    ProseSentenceMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
