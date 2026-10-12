package eu.ciechanowiec.adocent.rule.wording;

/**
 * Whether a corpus of wording is matched with regard to the case it is written in.
 *
 * <p>The choice belongs to the corpus rather than to the walk over a document, because it is a
 * property of what the corpus holds. A corpus of demonyms and one of proper names are matched case
 * for case, since the wrong case is a different word, while a corpus of abbreviations is not, since
 * an abbreviation shortens the same word wherever a sentence puts it.
 *
 * <p>The choice is carried as an inline flag written into the expression rather than as a compile
 * flag, so a corpus and the entries of that corpus are matched under one rule without the value
 * having to travel beside every expression built from them.
 */
public enum WordingCase {

    /**
     * Matches the corpus however its wording is cased.
     */
    ANY("(?i)"),

    /**
     * Matches the corpus however its wording is cased, in every script rather than in ASCII alone.
     *
     * <p>The plain case-insensitive flag folds the case of ASCII letters only, and the word boundary
     * it is written beside recognizes an ASCII word only. A corpus written in a language whose
     * alphabet reaches past ASCII needs both of them widened, which is what this choice does and what
     * separates it from the one above.
     */
    ANY_SCRIPT("(?iU)"),

    /**
     * Matches the corpus only where the wording is cased as the corpus writes it.
     */
    EXACT(""),

    /**
     * Preserves literal case while recognizing word boundaries in every supported alphabet.
     */
    EXACT_SCRIPT("(?U)");

    private final String flag;

    WordingCase(String flag) {
        this.flag = flag;
    }

    /**
     * Writes this choice into an expression.
     *
     * @param expression the expression to match the wording with
     * @return the expression, carrying the inline flag this choice stands for
     */
    public String flagged(String expression) {
        return this.flag + expression;
    }
}
