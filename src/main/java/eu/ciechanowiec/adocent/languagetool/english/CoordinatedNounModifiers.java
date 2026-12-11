package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Coordinated singular nouns that modify one plural head.
 *
 * <p>LanguageTool's {@code MANY_NN} and {@code MANY_NN_U} rules can stop at the first singular
 * modifier in wording such as {@code several redirect and error counts} or {@code many small
 * software, hardware, and consulting firms}. The quantifier governs the plural head {@code counts}
 * or {@code firms}, and the nouns before it state which counts or firms they are, even when one of
 * them is uncountable. A conjunction followed by one or more nominal modifiers and a plural head
 * proves that structure, and a series may place further modifiers, separated by commas, before the
 * conjunction. The tagger reads the plural noun {@code counts} only as the verb {@code VBZ}. The
 * finite verb directly after it proves that the first apparent verb is instead the plural noun
 * homograph. A singular head or no conjunction leaves the upstream agreement finding intact.
 */
@UtilityClass
final class CoordinatedNounModifiers {

    private static final Set<String> RULES = Set.of("MANY_NN", "MANY_NN_U");

    private static final String COMMA = ",";

    private static final Set<String> COORDINATION = Set.of("and", "or", "&");

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    private static final List<String> PLURAL = List.of("NNS", "NNPS");

    private static final List<String> MODIFIER = List.of("NN", "JJ");

    /**
     * Keeps a match unless the following tokens complete coordinated modifiers of a plural head.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULES.contains(match.getRule().getId())
            || !coordinatedPluralHead(tokensAfter(match));
    }

    private static List<AnalyzedTokenReadings> tokensAfter(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        return marked.isEmpty() ? List.of() : MarkedTokens.after(match, marked.getLast());
    }

    /*
     * Commas and further modifiers of the series may stand between the match and the conjunction.
     */
    private static boolean coordinatedPluralHead(List<AnalyzedTokenReadings> tokens) {
        int conjunction = IntStream.range(0, tokens.size())
            .filter(index -> !COMMA.equals(tokens.get(index).getToken()) && !singularModifier(tokens.get(index)))
            .findFirst()
            .orElse(tokens.size());
        return conjunction < tokens.size() && coordination(tokens.get(conjunction))
            && pluralHeadAfterCoordination(tokens.subList(conjunction, tokens.size()));
    }

    /*
     * The scan starts after the conjunction and stops at the first token that is a plural noun or is
     * not a singular modifier. A plural noun there is the head, and the head is modified when at least
     * one token stands between the conjunction and it.
     */
    private static boolean pluralHeadAfterCoordination(List<AnalyzedTokenReadings> tokens) {
        int stop = IntStream.range(1, tokens.size())
            .filter(index -> pluralNoun(tokens, index) || !singularModifier(tokens.get(index)))
            .findFirst()
            .orElse(tokens.size());
        boolean head = stop < tokens.size() && pluralNoun(tokens, stop);
        return head && tokens.subList(1, stop).stream().anyMatch(CoordinatedNounModifiers::singularModifier);
    }

    private static boolean coordination(AnalyzedTokenReadings reading) {
        return COORDINATION.stream().anyMatch(item -> item.equalsIgnoreCase(reading.getToken()));
    }

    private static boolean pluralNoun(List<AnalyzedTokenReadings> readings, int index) {
        AnalyzedTokenReadings reading = readings.get(index);
        return taggedPlural(reading) || verbTaggedPlural(readings, index);
    }

    private static boolean taggedPlural(AnalyzedTokenReadings reading) {
        return PLURAL.stream().anyMatch(reading::hasPosTagStartingWith);
    }

    private static boolean verbTaggedPlural(List<AnalyzedTokenReadings> readings, int index) {
        return index + 1 < readings.size()
            && readings.get(index).hasPosTagStartingWith("VBZ")
            && finiteVerb(readings.get(index + 1));
    }

    private static boolean finiteVerb(AnalyzedTokenReadings reading) {
        return FINITE.stream().anyMatch(reading::hasPosTagStartingWith);
    }

    private static boolean singularModifier(AnalyzedTokenReadings reading) {
        return MODIFIER.stream().anyMatch(reading::hasPosTagStartingWith);
    }
}
