package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A nominal complement of {@code to} mistaken for an inflected infinitive.
 *
 * <p>The first upstream pattern accepts any verb phrase before {@code to}. Its noun exceptions
 * depend on chunk tags, but the chunker can put {@code guests} in a verb phrase in {@code Admission
 * is limited to guests with reservations}. A noun reading alone cannot decide this: {@code needs to
 * guests with reservations} has the same noun reading and really does require an infinitive.
 *
 * <p>Verb valency supplies the missing context. The verbs below take a nominal {@code to} complement,
 * or transfer an explicitly stated object to a recipient. Inflection is read from the analyzed verb
 * lemma, and no recipient vocabulary is excluded. Verbs admitting an infinitive, such as
 * {@code apply}, {@code agree}, and {@code plan}, deliberately establish neither construction.
 *
 * <p>The second pattern also mistakes the affected noun after {@code what happens to} for a verb.
 * Its upstream exception requires a noun-phrase end tag that the chunker can lose. The interrogative
 * {@code what}, optionally followed by a modal, establishes the event reading of {@code happen}.
 * A personal subject or {@code who} does not: {@code she happens to knows} needs an infinitive.
 */
@UtilityClass
final class PrepositionalTo {

    private static final String PATTERN = "TO_NON_BASE[1]";

    private static final int CONTEXT = 3;

    private static final String PLURAL_NOUN = "NNS";

    private static final Set<String> NOMINAL_COMPLEMENT = Set.of(
        "add", "adhere", "amount", "belong", "conform", "contribute", "limit", "pertain",
        "react", "refer", "relate", "reply", "respond", "restrict", "revert"
    );

    private static final Set<String> TRANSFER = Set.of(
        "add", "allocate", "assign", "attach", "award", "give", "grant", "lend", "return"
    );

    /**
     * Keeps a match unless its noun is the complement of a recognized prepositional construction.
     *
     * @param match the original upstream match, before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        boolean complement = PATTERN.equals(match.getRule().getFullId()) && nominal(match);
        boolean event = "TO_NON_BASE[2]".equals(match.getRule().getFullId()) && affected(match);
        return !(complement || event);
    }

    private static boolean affected(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = PatternTokens.of(match);
        if (tokens.size() != CONTEXT || !tokens.getLast().hasPosTag(PLURAL_NOUN)) {
            return false;
        }
        AnalyzedTokenReadings governor = tokens.getFirst();
        return verbIn(governor, Set.of("happen")) && eventSubject(match, governor);
    }

    private static boolean eventSubject(RuleMatch match, AnalyzedTokenReadings governor) {
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, governor).reversed();
        return before.stream().skip(!before.isEmpty() && before.getFirst().hasPosTag("MD") ? 1 : 0)
            .findFirst()
            .filter(token -> "what".equalsIgnoreCase(token.getToken()))
            .filter(token -> token.hasPosTag("WP") || token.hasPosTag("WDT"))
            .isPresent();
    }

    private static boolean nominal(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = PatternTokens.of(match);
        if (tokens.size() != CONTEXT || !tokens.getLast().hasPosTag(PLURAL_NOUN)) {
            return false;
        }
        AnalyzedTokenReadings governor = tokens.getFirst();
        return verbIn(governor, NOMINAL_COMPLEMENT) || transferred(match, governor);
    }

    private static boolean transferred(RuleMatch match, AnalyzedTokenReadings object) {
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, object);
        return object.hasPosTagStartingWith("NN") && !before.isEmpty()
            && verbIn(before.getLast(), TRANSFER);
    }

    private static boolean verbIn(AnalyzedTokenReadings token, Set<String> lemmas) {
        return token.getReadings().stream()
            .filter(reading -> Optional.ofNullable(reading.getPOSTag()).orElse("").startsWith("VB"))
            .anyMatch(reading -> Optional.ofNullable(reading.getLemma()).filter(lemmas::contains).isPresent());
    }
}
