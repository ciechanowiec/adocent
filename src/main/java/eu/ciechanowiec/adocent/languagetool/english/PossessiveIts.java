package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Possessive uses that LanguageTool's {@code ITS_TO_IT_S} patterns read as contractions.
 *
 * <p>The upstream rule is made of several separately numbered patterns. Its first pattern mistakes
 * {@code own} for the opening of a verb phrase in an ordinary {@code its own} noun phrase, and it
 * follows a statistical chunker that opens a verb phrase at a modifier, such as {@code recorded} or
 * {@code content-language}, depending on words elsewhere in the sentence. Its fifth
 * pattern mistakes an adverb chunk followed by a noun for a clause, even though the token directly
 * after {@code its} carries a noun reading. The other patterns remain useful checks of contractions
 * such as {@code its because}, {@code its still sunny}, and {@code its impossible}.
 */
@UtilityClass
final class PossessiveIts {

    private static final String RULE = "ITS_TO_IT_S";

    private static final String ADVERB_PATTERN = "ITS_TO_IT_S[5]";

    private static final String OWN = "own";

    private static final String FIRST_PATTERN = "ITS_TO_IT_S[1]";

    private static final String CONJUNCTION_PATTERN = "ITS_TO_IT_S[2]";

    private static final Set<String> MODIFIED_PATTERNS = Set.of(FIRST_PATTERN, CONJUNCTION_PATTERN, ADVERB_PATTERN);

    private static final Set<String> COORDINATORS = Set.of("and", "or");

    private static final Set<String> FINITE = Set.of("VBZ", "VBD", "VBP", "MD");

    private static final Pattern COMPOUND = Pattern.compile("\\p{L}+(?:-\\p{L}+)+");

    /**
     * Keeps a match unless the analyzed token after {@code its} proves the possessive reading.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        if (!RULE.equals(match.getRule().getId())) {
            return true;
        }
        boolean contractible = next(match).map(token -> contractionPossible(match, token)).orElse(true);
        return !nominal(match) && contractible;
    }

    /*
     * A possessive its opens a noun phrase whose head a modifier may precede: a past participle or an
     * adjective, as in its named notice zone, or a hyphenated compound, as in its content-language
     * segment. The tagger reads such a compound as no word at all, and the chunker then often opens a
     * verb phrase at the modifier, which is the reading of it is that the first pattern expects.
     *
     * The words around the phrase decide between the two readings. A preposition takes a noun phrase,
     * and a coordinator joins one to the noun phrase before it, as in an item and its directly attached
     * list, while an adverb may grade the modifier. The tagger also reads an adverb such as directly as
     * a conjunction, so the pattern expecting a conjunction after its reads it as well. A phrase followed
     * directly by a finite verb is that verb's subject, as in Its recorded shelf matches the reader,
     * because it is recorded shelf matches would hold two finite verbs and nothing joining them. No
     * contraction can occupy either phrase. A modifier with no common noun after it, as in and its
     * directly finished, or a phrase that ends where a predicate could, as in Its hard work., still
     * leaves the contraction possible.
     */
    private static boolean nominal(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace())).toList();
        List<AnalyzedTokenReadings> phrase = tokens.stream()
            .filter(token -> token.getStartPos() >= PatternTokens.end(match))
            .dropWhile(token -> token.hasPosTagStartingWith("RB") && !token.hasPosTag("VBN"))
            .toList();
        boolean governed = tokens.stream().filter(token -> token.getEndPos() <= PatternTokens.start(match))
            .toList().reversed().stream().findFirst().filter(PossessiveIts::governing).isPresent();
        boolean modified = phrase.size() > 1 && modifying(phrase.getFirst()) && common(phrase.get(1));
        boolean placed = governed || predicated(phrase.subList(Math.min(2, phrase.size()), phrase.size()));
        return MODIFIED_PATTERNS.contains(match.getRule().getFullId()) && modified && placed;
    }

    private static boolean governing(AnalyzedTokenReadings token) {
        return token.hasPosTag("IN") || COORDINATORS.contains(token.getToken().toLowerCase(Locale.ROOT));
    }

    private static boolean modifying(AnalyzedTokenReadings token) {
        return token.hasPosTag("VBN") || token.hasPosTag("JJ") || COMPOUND.matcher(token.getToken()).matches();
    }

    /*
     * A proper noun after a participle names what the participle reports, as in it's called Atlas,
     * so only a common noun heads the phrase.
     */
    private static boolean common(AnalyzedTokenReadings token) {
        return tags(token).anyMatch(tag -> tag.startsWith("NN") && !tag.startsWith("NNP"));
    }

    /*
     * The head may be a compound of several nouns, so the verb can follow any of them, as long as
     * only nouns stand between the head and the verb.
     */
    private static boolean predicated(List<AnalyzedTokenReadings> rest) {
        List<AnalyzedTokenReadings> beyond = rest.stream().dropWhile(PossessiveIts::common).toList();
        return Stream.of(rest, beyond).filter(tokens -> !tokens.isEmpty())
            .anyMatch(tokens -> tags(tokens.getFirst()).anyMatch(FINITE::contains));
    }

    private static Stream<String> tags(AnalyzedTokenReadings token) {
        return token.getReadings().stream().map(AnalyzedToken::getPOSTag).filter(Objects::nonNull);
    }

    private static boolean contractionPossible(RuleMatch match, AnalyzedTokenReadings token) {
        return !OWN.equalsIgnoreCase(token.getToken())
            && !(ADVERB_PATTERN.equals(match.getRule().getFullId())
                && token.hasPosTagStartingWith("NN"));
    }

    private static Optional<AnalyzedTokenReadings> next(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= PatternTokens.end(match))
            .findFirst();
    }
}
