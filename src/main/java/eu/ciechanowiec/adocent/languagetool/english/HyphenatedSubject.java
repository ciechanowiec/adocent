package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A hyphenated sign or log compound that heads a determined subject before its predicate.
 *
 * <p>The upstream {@code SIGN_IN} rule trusts a verb-phrase chunk tag. The pinned OpenNLP runtime
 * can assign that tag to the noun in {@code the next sign-in asks}, so phrase membership alone
 * cannot establish verb use. A determiner before the compound and a finite predicate after it
 * establish a noun subject independently of the chunk tags. Only adjectives may intervene before
 * the compound and only adverbs after it, so the reading never searches across another clause.
 */
@UtilityClass
final class HyphenatedSubject {

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    /**
     * Keeps a match unless the compound heads a determined subject with an adjacent predicate.
     *
     * @param match the original upstream match, before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !"SIGN_IN".equals(match.getRule().getId()) || MarkedTokens.of(match).stream()
            .noneMatch(compound -> determined(match, compound) && predicated(match, compound));
    }

    private static boolean determined(RuleMatch match, AnalyzedTokenReadings compound) {
        return MarkedTokens.before(match, compound).reversed().stream()
            .dropWhile(token -> token.hasPosTagStartingWith("JJ"))
            .findFirst()
            .filter(token -> token.hasPosTag("DT") || token.hasPosTag("PRP$"))
            .isPresent();
    }

    private static boolean predicated(RuleMatch match, AnalyzedTokenReadings compound) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= compound.getEndPos())
            .dropWhile(token -> token.hasPosTagStartingWith("RB"))
            .findFirst()
            .filter(predicate -> FINITE.stream().anyMatch(predicate::hasPosTag))
            .isPresent();
    }
}
