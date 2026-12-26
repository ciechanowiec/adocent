package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedToken;
import java.util.Set;

/**
 * One word beside a comma, with the questions its grammatical readings answer.
 *
 * <p>The engine often leaves a word both a noun and a verb, so a word can be a finite verb without being
 * one for certain. A word it doesn't know is taken for a noun, because most such words are names.
 *
 * @param token the grammatical readings of the word
 */
record SeriesWord(TaggedToken token) {

    private static final String NOUN = "NN";

    private static final String BASE = "VB";

    private static final Set<String> FINITE = Set.of("VBZ", "VBP", "VBD", "MD");

    private static final Set<String> PRONOUN = Set.of("PRP", "PRP_S1S", "PRP_S1P", "PRP_S2S", "PRP_S2P");

    boolean unknown() {
        return this.token().tags().isEmpty();
    }

    boolean noun() {
        return this.unknown() || this.token().tagged(NOUN);
    }

    boolean describing() {
        return this.noun() || this.token().tagged("JJ") || this.token().tagged("CD");
    }

    boolean pronoun() {
        return this.token().tags().stream().anyMatch(PRONOUN::contains);
    }

    boolean determiner() {
        return this.token().tagged("DT") || this.token().tagged("PRP$");
    }

    /**
     * Says whether the word is an adverb or an exclamation and can't be a noun, an adjective or a verb.
     *
     * @return whether the word only modifies or exclaims
     */
    boolean adverb() {
        boolean modifying = this.token().tagged("RB") || this.token().tagged("UH");
        boolean other = this.token().tagged(NOUN) || this.token().tagged("JJ") || this.token().tagged(BASE);
        return modifying && !other;
    }

    boolean reads(String tag) {
        return this.token().tags().contains(tag);
    }

    /**
     * Says whether the word can be a finite verb or a command.
     *
     * @return whether one of its readings is such a verb
     */
    boolean finite() {
        return this.reads(BASE) || this.token().tags().stream().anyMatch(FINITE::contains);
    }

    /**
     * Says whether the word is a finite verb wherever it stands.
     *
     * @return whether it has such a reading and none as a noun, a determiner or a preposition
     */
    boolean surelyFinite() {
        boolean other = this.token().tagged(NOUN) || this.token().tagged("DT") || this.token().tagged("IN");
        return !other && this.token().tags().stream().anyMatch(FINITE::contains);
    }
}
