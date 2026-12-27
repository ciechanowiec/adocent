package eu.ciechanowiec.adocent.host.guarded.ignore;

/**
 * What Git answered about one probe of the ignore guarantee.
 *
 * @param source  the file holding the pattern that decided the probe, empty when no pattern did
 * @param line    the line of that pattern in its file, empty when no pattern did
 * @param pattern the pattern that decided the probe, empty when no pattern did
 * @param probe   the path Git was asked about
 */
record IgnoreDecision(String source, String line, String pattern, String probe) {

    /**
     * The answer for a probe Git said nothing about.
     */
    static final IgnoreDecision NONE = new IgnoreDecision("", "", "", "");

    private static final String NEGATION = "!";

    /**
     * Says whether a pattern decided the probe at all.
     *
     * @return whether the probe matched a pattern, ignoring or re-including it
     */
    boolean matched() {
        return !this.pattern().isEmpty();
    }

    /**
     * Says whether the deciding pattern re-includes the probe rather than ignoring it.
     *
     * @return whether the pattern is a negation
     */
    boolean reincludes() {
        return this.pattern().startsWith(NEGATION);
    }
}
