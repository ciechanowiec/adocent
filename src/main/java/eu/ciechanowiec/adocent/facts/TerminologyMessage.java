package eu.ciechanowiec.adocent.facts;

/**
 * Stable identities of the messages the terminology rules raise.
 */
public enum TerminologyMessage implements FindingWording {

    /**
     * A shortened word that prose writes out.
     */
    SHORTENED_WORD("message.terminology.abbreviations.shortened"),

    /**
     * An acronym spelled out only in another section.
     */
    ACRONYM_OTHER_SECTION("message.terminology.acronyms.otherSection"),

    /**
     * An acronym used before the document expands it.
     */
    ACRONYM_UNEXPANDED("message.terminology.acronyms.unexpanded"),

    /**
     * An expansion of an acronym that needs none.
     */
    ACRONYM_NEEDLESS("message.terminology.acronyms.needless"),

    /**
     * An acronym expanded a second time in its scope.
     */
    ACRONYM_EXPANDED_AGAIN("message.terminology.acronyms.expandedAgain"),

    /**
     * An acronym expanded in another form than the established one.
     */
    ACRONYM_VARIED("message.terminology.acronyms.varied"),

    /**
     * A full name written again after its acronym was introduced.
     */
    ACRONYM_RENAMED("message.terminology.acronyms.renamed"),

    /**
     * A collective noun that does not belong to the group.
     */
    COLLECTIVE_NOUN("message.terminology.groupTerms.collective"),

    /**
     * A collective noun whose dictionary form the sentence inflects.
     */
    COLLECTIVE_INFLECTED("message.terminology.groupTerms.inflected"),

    /**
     * A word that the acronym before it already expresses.
     */
    ACRONYM_REPETITION("message.terminology.rasSyndrome.repetition"),

    /**
     * A form of a term that the document did not choose.
     */
    TERM_VARIANT("message.terminology.termForm.variant"),

    /**
     * A spelling outside the one the word list fixes.
     */
    WORD_LIST_SPELLING("message.terminology.wordList.spelling"),

    /**
     * A spelling outside the word list, which offers several forms.
     */
    WORD_LIST_CHOICES("message.terminology.wordList.choices");

    private final String id;

    TerminologyMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
