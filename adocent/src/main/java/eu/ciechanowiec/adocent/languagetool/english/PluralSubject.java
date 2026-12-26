package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A plural noun read as the verb a misspelled {@code from} would follow.
 *
 * <p>LanguageTool's first {@code TYPO_FORM_FROM} pattern opens with a verb phrase before {@code form}
 * and reads {@code form} as a misspelled {@code from}, as in {@code Hope to hear form them}. The chunker
 * can mark a plural noun as that verb phrase, as it marks {@code instances} in {@code the resulting
 * instances form the list}. A token the dictionary reads only as a plural noun is no verb, so the
 * premise of the pattern fails, and there the noun is the subject {@code form} agrees with.
 *
 * <p>A token with any verb reading keeps the finding, as {@code downloads} does in {@code The user
 * downloads form the server}, and so do the other patterns of the rule.
 */
@UtilityClass
final class PluralSubject {

    private static final String PATTERN = "TYPO_FORM_FROM[1]";

    /**
     * Keeps a match unless the pattern took a plural noun for the verb it opens with.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !subject(PatternTokens.of(match));
    }

    private static boolean subject(List<AnalyzedTokenReadings> tokens) {
        return tokens.stream()
            .findFirst()
            .filter(first -> first.hasPosTag("NNS"))
            .filter(first -> !first.hasPosTagStartingWith("VB"))
            .isPresent();
    }
}
