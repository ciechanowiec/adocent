package eu.ciechanowiec.adocent.rule.citation.signal;

/**
 * A complete quantity or both scope, with its original location and written-form policy.
 *
 * @param signal  the comparable identity and exact source span
 * @param spelled whether words occur in the expression, so it can also be an overreach signal
 */
public record CountMatch(SignalMatch signal, boolean spelled) {

    /**
     * Preserves the aggregate-claim boundary for a single member written as a word.
     * The value one remains available to quoted evidence and to compound numbers.
     *
     * @return whether this reading can trigger a claim finding
     */
    boolean aggregate() {
        return !this.spelled() || !"count:1".equals(this.signal().name());
    }
}
