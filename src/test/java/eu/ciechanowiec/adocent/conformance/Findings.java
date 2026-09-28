package eu.ciechanowiec.adocent.conformance;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The findings one lint run wrote, read back the way a reader of the output reads them.
 *
 * <p>Parsing lives here rather than in the readings, so that a reading states what it expects of the
 * run rather than how a JSON array is walked.
 *
 * @param written the standard output of the lint run
 */
record Findings(String written) {

    private static final String RULE = "rule";

    private static final String PATH = "path";

    private static final String LINE = "line";

    private static final String MESSAGE = "message";

    /**
     * Says whether the run wrote one JSON object holding an array of findings, which is the whole
     * shape the output has.
     *
     * <p>Malformed output is answered rather than thrown, so that a reading of it reports what the
     * run wrote instead of ending in a parse failure that says nothing about the run.
     *
     * @return whether the output parses, and parses as an object with an array of findings
     */
    boolean wellFormed() {
        try {
            return this.parsed().isArray();
        } catch (JacksonException _) {
            return false;
        }
    }

    /**
     * Counts the findings the run raised.
     *
     * @return how many findings the output states
     */
    int count() {
        return this.parsed().size();
    }

    /**
     * Names the rules the run raised a finding for.
     *
     * @return every rule ID named by a finding, each once
     */
    Set<String> rules() {
        return this.entries()
            .map(finding -> finding.get(RULE).asString())
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Says whether every finding names a file and a line inside it.
     *
     * <p>A finding an author cannot open is not a finding, so a source location is read as part of
     * the output being well formed rather than as a nicety of it.
     *
     * @return whether every finding carries a path and a positive line number
     */
    boolean located() {
        return this.entries().allMatch(
            finding -> !finding.get(PATH).asString().isBlank() && finding.get(LINE).asInt() > 0
        );
    }

    /**
     * States every finding one to a line, for the reading to hand to whoever reads the build.
     *
     * @return the findings as text, one line each
     */
    String stated() {
        return this.entries()
            .map(
                finding -> "  %s:%d %s %s".formatted(
                    finding.get(PATH).asString(), finding.get(LINE).asInt(),
                    finding.get(RULE).asString(), finding.get(MESSAGE).asString()
                )
            )
            .collect(Collectors.joining(System.lineSeparator()));
    }

    private Stream<JsonNode> entries() {
        return StreamSupport.stream(this.parsed().spliterator(), false);
    }

    private JsonNode parsed() {
        return new ObjectMapper().readTree(this.written()).required("findings");
    }
}
