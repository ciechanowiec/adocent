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
 * <p>The {@code LanguageTool} group is the one exception, and it is not adocent's to name. A rule of
 * that group carries the upstream identifier LanguageTool itself declares, which is written in
 * capitals with underscores and occasionally a hyphen or a letter outside ASCII. Rewriting those
 * into PascalCase would leave the configuration file naming a rule the engine cannot be asked
 * about, so the name part is read under the upstream form when, and only when, the group is
 * {@code LanguageTool}.
 *
 * @param group the group part of the rule ID
 * @param name  the name part of the rule ID
 */
public record RuleId(String group, String name) implements Comparable<RuleId> {

    /*
     * The group whose names LanguageTool declares rather than adocent. This is held privately
     * because the API document a rule author reads states the methods of this package rather than
     * its fields, and a public constant would be an exposed member that document never writes out.
     */
    private static final String LANGUAGE_TOOL = "LanguageTool";

    private static final Pattern PASCAL_CASE = Pattern.compile("[A-Z][A-Za-z0-9]*");

    /*
     * The letter ranges cover the Latin script through Latin Extended-B, which is what the pinned
     * LanguageTool version needs for the Polish rule names it declares. The pattern is written out
     * rather than derived so that the configuration schema can state the same one.
     */
    private static final Pattern UPSTREAM = Pattern.compile(
        "[A-Za-z0-9_\\u00C0-\\u024F][A-Za-z0-9_\\-\\u00C0-\\u024F]*"
    );

    /**
     * Reads a rule ID written as one string.
     *
     * @param written the rule ID as it appears in a configuration file or a directive
     * @return the rule ID, or an empty result when the text does not name a rule of any group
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
     * <p>This is how a custom rule writes its own identity, so a name its group does not accept
     * stops the run rather than reaching the effective registry as a rule nothing can address.
     *
     * @param group the group part of the rule ID
     * @param name  the name part of the rule ID
     * @return the rule ID
     * @throws FailedRunException when either part is not a name its group accepts
     */
    public static RuleId of(String group, String name) {
        return paired(group, name).orElseThrow(
            () -> new FailedRunException(
                "The rule ID %s.%s is not a name of the %s group".formatted(group, name, group)
            )
        );
    }

    private static Optional<RuleId> paired(String group, String name) {
        return PASCAL_CASE.matcher(group).matches() && named(group, name)
            ? Optional.of(new RuleId(group, name))
            : Optional.empty();
    }

    private static boolean named(String group, CharSequence name) {
        Pattern expected = LANGUAGE_TOOL.equals(group) ? UPSTREAM : PASCAL_CASE;
        return expected.matcher(name).matches();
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
