package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the prose rules of both languages raise about word choice.
 */
public enum ProseMessage implements FindingWording {

    /**
     * An apology standing in for a stated gap.
     */
    APOLOGY("message.prose.apologizing.apology"),

    /**
     * An archaic word.
     */
    ARCHAISM("message.prose.archaisms.archaic"),

    /**
     * A cliche.
     */
    CLICHE("message.prose.cliches.cliche"),

    /**
     * A profanity.
     */
    PROFANITY("message.prose.cursing.profanity"),

    /**
     * A lead-in announcing a statement instead of making it.
     */
    EMPTY_LEAD_IN("message.prose.emptyLeadIn.announcement"),

    /**
     * A legalism with the plain word due in its place.
     */
    LEGALISM("message.prose.formal.legalism"),

    /**
     * An office idiom.
     */
    OFFICE_IDIOM("message.prose.jargon.idiom"),

    /**
     * A word that does not carry the sense the sentence needs.
     */
    MALAPROPISM("message.prose.malapropisms.sense"),

    /**
     * The longer variant of a word.
     */
    LONGER_VARIANT("message.prose.needless.longer"),

    /**
     * A form outside the standard language.
     */
    NONWORD("message.prose.nonwords.nonword"),

    /**
     * A term that demeans a group.
     */
    OFFENSIVE("message.prose.offensiveTerms.offensive"),

    /**
     * An oxymoron.
     */
    OXYMORON("message.prose.oxymorons.contradiction"),

    /**
     * A label telling the reader a task is undemanding.
     */
    PATRONIZING("message.prose.patronizing.undemanding"),

    /**
     * An internet abbreviation.
     */
    SLANG("message.prose.slang.abbreviation"),

    /**
     * A wordy phrase.
     */
    WORDY("message.prose.tooWordy.wordy"),

    /**
     * A degree modifier on an absolute adjective.
     */
    UNCOMPARABLE("message.prose.uncomparables.degree"),

    /**
     * A word weakening a claim without stating its limits.
     */
    WEAKENING("message.prose.weakeningWords.weakening");

    private final String id;

    ProseMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
