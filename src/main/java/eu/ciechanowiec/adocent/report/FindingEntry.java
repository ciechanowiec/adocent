package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Severity;
import java.util.stream.Stream;

/**
 * One finding as a reader meets it in a report.
 *
 * <p>A finding takes two lines rather than one. Where it was raised, how much it weighs, and which
 * rule raised it are short and line up down the report, and what the rule complains about is a
 * sentence written for a person. Putting the sentence on the first line would push the columns apart
 * on every entry and fold the longest of them at the width of whatever terminal happened to read it.
 *
 * @param finding the finding to write
 * @param place   the column the location of a finding is written in
 */
record FindingEntry(ReportedFinding finding, Column place) {

    private static final String INDENT = "  ";

    private static final Column WEIGHT = Column.of(Severity.WARNING.label());

    /**
     * Writes the finding.
     *
     * @param decoration how the stream the report goes to is written
     * @return the two lines the finding takes up
     */
    Stream<String> lines(Decoration decoration) {
        return Stream.of(this.stated(decoration), this.complaint());
    }

    /*
     * The location and the severity are written with their filler after them rather than inside them,
     * because what is written carries color and color takes up no width on the screen it reaches.
     */
    private String stated(Decoration decoration) {
        String location = this.finding().location();
        String weight = this.finding().severity().label();
        String weighed = this.marked(decoration) + this.colored(decoration, weight) + WEIGHT.filler(weight);
        return INDENT + decoration.faint(location) + this.place().filler(location) + weighed
            + decoration.cyan(this.finding().rule());
    }

    private String complaint() {
        return INDENT + this.place().skipped() + this.finding().message();
    }

    private String marked(Decoration decoration) {
        return this.finding().weighs() ? decoration.failed() : decoration.warned();
    }

    private String colored(Decoration decoration, String weight) {
        return this.finding().weighs() ? decoration.red(weight) : decoration.yellow(weight);
    }
}
