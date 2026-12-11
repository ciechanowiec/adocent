package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Optional;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * WordPress used as an application rather than as a publication platform.
 *
 * <p>Permissions and settings live in WordPress. A platform-name collocation alone cannot decide
 * that the author meant publication on it, so that name cannot establish a preposition error.
 */
@UtilityClass
final class ApplicationCollocation {

    private static final String RULE = "IN_FACEBOOK";

    private static final Pattern APPLICATION = Pattern.compile("in\\s+WordPress", Pattern.CASE_INSENSITIVE);

    /**
     * Keeps platform collocations except the ambiguous application name.
     *
     * @param match the upstream match
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || Optional.ofNullable(match.getSentence())
                .map(sentence -> sentence.getText().substring(match.getFromPos(), match.getToPos()))
                .filter(text -> APPLICATION.matcher(text).matches())
                .isEmpty();
    }
}
