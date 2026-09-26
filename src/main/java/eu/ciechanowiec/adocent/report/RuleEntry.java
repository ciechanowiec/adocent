package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Severity;

/**
 * One rule as a reader meets it in a listing of the effective registry.
 *
 * <p>A rule takes one line, because a listing of several hundred rules is scanned rather than read. A
 * rule no lint run executes is written faint and says so where the languages of the others are
 * written, so a reader looking for what runs finds it without reading past what does not.
 *
 * @param rule       the rule to write
 * @param identifier the column the rule ID is written in
 */
record RuleEntry(ReportedRule rule, Column identifier) {

    private static final String INDENT = "  ";

    private static final String SPACE = " ";

    private static final String OFF = "off";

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
        String written = INDENT + this.named(decoration) + this.identifier().filler(identity)
            + weight + WEIGHT.filler(weight) + this.languages();
        return this.rule().runs() ? written : decoration.faint(written);
    }

    /*
     * The name of a rule that runs is what a reader looks the rule up by and carries the color of a
     * name. The name of a rule that does not run carries none, because the whole of its line is
     * written faint and a color inside faint text would end the faintness where it ends.
     */
    private String named(Decoration decoration) {
        return this.rule().runs() ? decoration.cyan(this.rule().id()) : this.rule().id();
    }

    private String languages() {
        return this.rule().runs() ? String.join(SPACE, this.rule().enabled()) : OFF;
    }
}
