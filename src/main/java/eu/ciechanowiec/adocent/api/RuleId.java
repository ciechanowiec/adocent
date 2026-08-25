package eu.ciechanowiec.adocent.api;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;

/**
 * The name every mention of a rule uses.
 *
 * <p>A rule ID is a pair of PascalCase names written {@code Group.RuleName}, and it is the same text
 * in the configuration file, in a suppression directive, and in command output. No two rules of the
 * effective registry share one.
 *
 * @param group the group part of the rule ID
 * @param name  the name part of the rule ID
 */
public record RuleId(String group, String name) implements Comparable<RuleId> {

    private static final Pattern PASCAL_CASE = Pattern.compile("[A-Z][A-Za-z0-9]*");

    /**
     * Reads a rule ID written as one string.
     *
     * @param written the rule ID as it appears in a configuration file or a directive
     * @return the rule ID, or an empty result when the text is not a pair of PascalCase names
     */
    public static Optional<RuleId> written(String written) {
        int separator = written.indexOf('.');
        return separator < 0
            ? Optional.empty()
            : paired(written.substring(0, separator), written.substring(separator + 1));
    }

    /**
     * Names a rule ID from its two parts.
     *
     * <p>This is how a custom rule writes its own identity, so a name that is not PascalCase stops
     * the run rather than reaching the effective registry as a rule nothing can address.
     *
     * @param group the group part of the rule ID
     * @param name  the name part of the rule ID
     * @return the rule ID
     * @throws FailedRunException when either part is not a PascalCase name
     */
    public static RuleId of(String group, String name) {
        return paired(group, name).orElseThrow(
            () -> new FailedRunException(
                "The rule ID %s.%s is not a pair of PascalCase names".formatted(group, name)
            )
        );
    }

    private static Optional<RuleId> paired(String group, String name) {
        return PASCAL_CASE.matcher(group).matches() && PASCAL_CASE.matcher(name).matches()
            ? Optional.of(new RuleId(group, name))
            : Optional.empty();
    }

    @Override
    public int compareTo(RuleId other) {
        return this.toString().compareTo(other.toString());
    }

    @Override
    @NonNull
    public String toString() {
        return "%s.%s".formatted(this.group, this.name);
    }
}
