package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/**
 * One finding of a lint run, read back from what the run answered with.
 *
 * <p>The fields are the fields of the answer and carry no more than the answer does, so the report
 * says exactly what a reader parsing the same answer would find. A finding read this way is the same
 * finding whether the lint ran on this machine or inside the runtime image.
 *
 * @param path     the path of the file the finding was raised against
 * @param rule     the complete rule ID of the rule that raised the finding
 * @param message  what the rule complains about
 * @param line     the line the finding was raised at
 * @param column   the column the finding was raised at
 * @param severity how much the finding weighs
 */
public record ReportedFinding(
    String path, String rule, String message, int line, int column, Severity severity
) {

    private static final String UNREADABLE = "The lint run answered with output adocent cannot read";

    private static final String PATH = "path";

    private static final String RULE = "rule";

    private static final String MESSAGE = "message";

    private static final String LINE = "line";

    private static final String COLUMN = "column";

    private static final String SEVERITY = "severity";

    /**
     * Reads every finding of one lint answer.
     *
     * @param json the array of findings the lint run answered with
     * @return the findings, in the order the run wrote them
     * @throws FailedRunException when the answer cannot be read as findings
     */
    public static List<ReportedFinding> listedIn(String json) {
        try {
            return JsonAnswer.of(json).entries().map(ReportedFinding::of).toList();
        } catch (JacksonException exception) {
            throw new FailedRunException(UNREADABLE, exception);
        }
    }

    /**
     * Writes where the finding was raised, the way an editor names a place in a file.
     *
     * @return the line and the column, separated by a colon
     */
    public String location() {
        return "%d:%d".formatted(this.line(), this.column());
    }

    /**
     * Tells whether the finding is one that makes a lint run return the finding exit code.
     *
     * @return {@code true} when the finding is of error severity
     */
    public boolean weighs() {
        return this.severity() == Severity.ERROR;
    }

    private static ReportedFinding of(JsonNode entry) {
        return new ReportedFinding(
            JsonAnswer.text(entry, PATH),
            JsonAnswer.text(entry, RULE),
            JsonAnswer.text(entry, MESSAGE),
            JsonAnswer.number(entry, LINE),
            JsonAnswer.number(entry, COLUMN),
            JsonAnswer.weight(entry, SEVERITY)
        );
    }
}
