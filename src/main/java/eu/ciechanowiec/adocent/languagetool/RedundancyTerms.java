package eu.ciechanowiec.adocent.languagetool;

import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * Redundancy entries whose surface text cannot establish meaning-preserving deletion.
 *
 * <p>A final outcome can differ from an interim outcome. Removing the adjective therefore changes
 * a permitted claim. The upstream entry never establishes that the distinction is absent, so neither
 * its singular nor its plural form supplies a reliable mandatory objection. Other entries retain
 * their existing scope. This boundary does not certify their semantics.
 */
@UtilityClass
final class RedundancyTerms {

    private static final String RULE = "EN_REDUNDANCY_REPLACE";

    private static final Pattern UNESTABLISHED = Pattern.compile("(?iU)final\\s+outcomes?");

    /**
     * Keeps every other upstream match and redundancy entry.
     *
     * @param shown the sentence the engine read, before source offset projection
     * @param match the actual upstream match
     * @return whether this match stays within the supported entry scope
     */
    static boolean keeps(String shown, RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || !UNESTABLISHED.matcher(shown.substring(match.getFromPos(), match.getToPos())).matches();
    }
}
