package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/**
 * One rule of the effective registry, read back from what the run answered with.
 *
 * <p>A rule is read for what a listing of the registry answers: which rules this repository runs, in
 * which languages, and how much a finding of each weighs. What a rule is for and what it rejects stay
 * in the answer itself, because a listing carrying them would be read a screen at a time rather than
 * scanned.
 *
 * @param id       the complete rule ID
 * @param group    the group part of the rule ID
 * @param severity how much a finding of the rule weighs
 * @param state    the applicable languages and their effective settings
 */
public record ReportedRule(String id, String group, Severity severity, ReportedSettings state) {

    private static final String UNREADABLE = "The registry listing answered with output adocent cannot read";

    private static final String ID = "id";

    private static final String GROUP = "group";

    private static final String SEVERITY = "severity";

    private static final String ENABLED = "enabled";

    private static final String APPLICABLE = "applicable";

    /**
     * Copies the languages so that a rule states the languages it was read with.
     */
    public ReportedRule(String id, String group, Severity severity, List<String> enabled) {
        this(id, group, severity, new ReportedSettings(enabled, ""));
    }

    /**
     * Reads every rule of one registry answer.
     *
     * @param json the array of rules the run answered with
     * @return the rules, in the order the run wrote them
     * @throws FailedRunException when the answer cannot be read as rules
     */
    public static List<ReportedRule> listedIn(String json) {
        try {
            return JsonAnswer.of(json).entries().map(ReportedRule::of).toList();
        } catch (JacksonException exception) {
            throw new FailedRunException(UNREADABLE, exception);
        }
    }

    /**
     * Gives the languages in which the rule runs.
     *
     * @return the language labels
     */
    public List<String> enabled() {
        return this.state().enabled();
    }

    /**
     * Tells whether a lint run executes the rule at all.
     *
     * @return {@code true} when at least one language enables the rule and has it apply
     */
    public boolean runs() {
        return !this.enabled().isEmpty();
    }

    /*
     * A rule is executed in a language only where the configuration enables it and the rule applies to
     * that language, which is the same pair of answers a lint run reads before executing a rule.
     */
    private static ReportedRule of(JsonNode entry) {
        List<String> applicable = affirmed(entry, APPLICABLE).toList();
        return new ReportedRule(
            JsonAnswer.text(entry, ID),
            JsonAnswer.text(entry, GROUP),
            JsonAnswer.weight(entry, SEVERITY),
            ReportedSettings.of(affirmed(entry, ENABLED).filter(applicable::contains).toList(), entry)
        );
    }

    /**
     * Reads a field holding an object of answers.
     *
     * @param entry the entry to read
     * @param field the name of the field
     * @return the name of every field of that object whose value is true
     * @throws FailedRunException when the entry carries no such field
     */
    private static Stream<String> affirmed(JsonNode entry, String field) {
        return JsonAnswer.required(entry, field).propertyStream()
            .filter(property -> property.getValue().booleanValue())
            .map(Map.Entry::getKey);
    }
}
