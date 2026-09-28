package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/**
 * One lint run read back from what it answered with: what it found, and what it read and ran.
 *
 * <p>The fields are the fields of the answer and carry no more than the answer does, so the report
 * says exactly what a reader parsing the same answer would find. A run read this way is the same run
 * whether the lint ran on this machine or inside the runtime image.
 *
 * @param findings the findings of the run, in the order it wrote them
 * @param context  what the run read and ran
 */
public record ReportedLint(List<ReportedFinding> findings, ReportedContext context) {

    private static final String UNREADABLE = "The lint run answered with output adocent cannot read";

    /**
     * Copies the findings so that the run states the findings it was read with.
     */
    public ReportedLint {
        findings = List.copyOf(findings);
    }

    @Override
    public List<ReportedFinding> findings() {
        return List.copyOf(this.findings);
    }

    /**
     * Reads one lint answer.
     *
     * @param json the object the lint run answered with
     * @return the run the answer states
     * @throws FailedRunException when the answer cannot be read as a lint run
     */
    public static ReportedLint of(String json) {
        try {
            JsonNode answer = JsonAnswer.object(json);
            return new ReportedLint(
                JsonAnswer.listing(JsonAnswer.required(answer, "findings")).entries().map(ReportedFinding::of).toList(),
                ReportedContext.of(answer)
            );
        } catch (JacksonException exception) {
            throw new FailedRunException(UNREADABLE, exception);
        }
    }
}
