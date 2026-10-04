package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.util.Set;

/**
 * The state one rule carries where the configuration file names neither it nor its category.
 *
 * <p>Nearly every rule is on, because the rule set nobody has been asked to think about is the one
 * the specification ships. What the specification leaves off is a LanguageTool rule of one of two
 * kinds.
 *
 * <p>The first contradicts a built-in rule. LanguageTool writes the two sides of a house-style
 * choice as a pair of rules and leaves the choosing to whoever runs it, so turning on the side the
 * built-in rules argue against would object to the very writing another rule of the same shipped set
 * requires, and no document could pass both.
 *
 * <p>The second objects to sound documentation more often than it finds a defect in one. Such a rule
 * reads a term the document defines as the dictionary word that term is spelled like, or reads a
 * sentence of some length as the shorter sentence it opens with, and what it asks for in answer
 * costs a reader more than what it objects to.
 *
 * <p>A rule of either kind stays recognized for configuration, so a project
 * wanting the rule may turn it on, and a project holding the opposite house style may turn a rule of
 * the first kind on and the built-in rule it argues with off.
 *
 * @param identifier the rule to give the state of
 */
record DefaultRuleState(RuleId identifier) {

    /*
     * Prose.OxfordComma requires the serial comma and SERIAL_COMMA_OFF objects to it. The
     * counterpart of that rule, SERIAL_COMMA_ON, asks for what Prose.OxfordComma asks for and
     * contradicts nothing, so it belongs in neither this set nor the reasoning behind it.
     */
    private static final Set<String> CONTRADICTING = Set.of("SERIAL_COMMA_OFF");

    /*
     * A_INFINITIVE objects to an article before a word its dictionary holds to be a verb, and a
     * document naming an operation as a thing writes a write, a read and a build as the nouns that
     * trade makes of them.
     * ARROWS treats an ASCII arrow-like sequence as a request for a typographic arrow, even where
     * the sequence is literal text or a plain navigation separator. Choosing either spelling is a
     * style decision rather than a defect the rule can settle from the sentence.
     * ARTICLE_MISSING objects to a bare noun its tagger holds countable, including a mass noun, a
     * noun already determined by a possessive, and the bare noun a fixed expression requires.
     * ARTICLE_UNNECESSARY objects to the article before a noun its dictionary holds uncountable,
     * which a document naming that noun as one thing among several of its kind writes on purpose.
     * COMMA_BEFORE_AND asks for a comma before a conjunction joining two clauses and reads a
     * conjunction joining two objects of one verb as though it joined two clauses. COMMA_WHICH reads
     * which opening an indirect question after tell as a relative pronoun and asks for a comma that
     * would make the question ungrammatical. HYPHEN_TO_EM_OR_COMMA objects to a plain hyphen used as
     * punctuation and recommends an em dash that Markup.NoDashes forbids, even though the typography
     * contract names the hyphen as the plain replacement for that dash. DYWIZ, its Polish
     * counterpart, objects to every hyphen written with a space on each side and asks for a compound
     * or an em dash, so it objects to that same replacement wherever it stands. USELESS_THAT asks for the
     * removal of a relative pronoun telling a reader where a clause begins, and asks for it even where
     * the pronoun is the subject of its own clause and cannot be removed at all.
     * EN_PLAIN_ENGLISH_REPLACE objects to a phrase its table calls wordy, and the table reads
     * precise wording as filler: the relative to that names a position, the number of of a stated
     * average, and the as a whole that names what a measurement covers. The Prose group carries the
     * entries of that table that state a defect, so what the rule adds beyond them is the
     * objections it gets wrong. E_PRIME_LOOSE and E_PRIME_STRICT ask an author to write without the
     * verb to be, which a document defining a term states the term with, so the two of them object
     * to every definition a specification is made of. READABILITY_RULE_DIFFICULT and
     * READABILITY_RULE_SIMPLE score a paragraph by a reading ease that weighs the syllables of a
     * word far more heavily than the words of a sentence, so a paragraph of ordinary length fails
     * on the vocabulary a document names its own subject with. The Readability group measures the
     * same property against a cap the specification states. SINGULAR_THAT_WHICH_WHO_AGREEMENT reads
     * ordinary wording such as to choose that span as a singular subject followed by a relative
     * clause, mistakes the noun span for a verb, and asks for agreement where no relative clause
     * exists.
     */
    private static final Set<String> OBJECTING = Set.of(
        "ARROWS", "ARTICLE_MISSING", "ARTICLE_UNNECESSARY", "A_INFINITIVE", "COMMA_BEFORE_AND",
        "COMMA_WHICH", "DYWIZ", "EN_PLAIN_ENGLISH_REPLACE", "E_PRIME_LOOSE", "E_PRIME_STRICT",
        "HYPHEN_TO_EM_OR_COMMA", "READABILITY_RULE_DIFFICULT", "READABILITY_RULE_SIMPLE",
        "SINGULAR_THAT_WHICH_WHO_AGREEMENT", "USELESS_THAT"
    );

    private static final String LANGUAGE_TOOL = "LanguageTool";

    /**
     * Says whether the rule runs against a document the configuration file says nothing about.
     *
     * @return whether the rule is on
     */
    boolean on() {
        return !LANGUAGE_TOOL.equals(this.identifier().group()) || shipped(this.identifier().name());
    }

    private static boolean shipped(String name) {
        return !CONTRADICTING.contains(name) && !OBJECTING.contains(name);
    }
}
