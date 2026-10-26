package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Severity;

/**
 * One rule as a reader meets it in a listing of the effective registry.
 *
 * <p>A rule takes one line, because a listing of several hundred rules is scanned rather than read. A
 * listed rule is available in at least one language, and its languages name where it can run.
 *
 * @param rule       the rule to write
 * @param identifier the column the rule ID is written in
 */
record RuleEntry(ReportedRule rule, Column identifier) {

    private static final String INDENT = "  ";

    private static final String SPACE = " ";

    private static final Column WEIGHT = Column.of(Severity.WARNING.label());

    /**
     * Writes the rule.
     *
     * @param decoration how the stream the listing goes to is written
     * @return the one line the rule takes up
     */
    String line(Decoration decoration) {
        String identity = this.rule().id();
        String weight = this.rule().severity().label();
        return INDENT + decoration.cyan(identity) + this.identifier().filler(identity)
            + weight + WEIGHT.filler(weight) + String.join(SPACE, this.rule().enabled())
            + (this.rule().state().settings().isEmpty() ? "" : SPACE + this.rule().state().settings());
    }
}
