package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedToken;
import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedWording;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A complete host sentence containing one supplemental relative clause in parentheses.
 *
 * <p>The relative construction establishes ordinary information without deciding its importance.
 * Both predicates retain their complete objects and boundaries. A condition used as a logical
 * operand or a bare quantity is not thereby classified as an ordinary aside.
 *
 * @param wording the complete original sentence
 */
record RelativeAside(String wording) {

    private static final String NOUN = "(?:the|a|an|this|that|these|those|my|your|our|their|his|her)\\s+\\p{L}+";

    private static final Set<String> FINITE = Set.of("VBZ", "VBP", "VBD");

    private static final Set<String> BASE = Set.of("VB");

    private static final Pattern SENTENCE = Pattern.compile(
        "\\s*(?<subject>" + NOUN + ")\\s+(?<aside>\\((?:who|which)\\s+" + predicate("relative") + "\\))\\s+"
            + predicate("host") + "[.!]\\s*",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS
    );

    /**
     * Reads an ordinary aside only inside a complete supported host.
     *
     * @return the original match, or no classification
     */
    Optional<MatchResult> information() {
        Matcher sentence = SENTENCE.matcher(this.wording());
        return sentence.matches() && nouns(sentence) && finite(sentence, "relative") && finite(sentence, "host")
            ? Optional.of(sentence.toMatchResult()) : Optional.empty();
    }

    private static boolean nouns(MatchResult sentence) {
        return Stream.of("subject", "relativeobject", "hostobject")
            .map(sentence::group).map(wording -> TaggedWording.tokens(wording).getLast())
            .allMatch(token -> token.tagged("NN"));
    }

    private static boolean finite(MatchResult sentence, String part) {
        Set<String> expected = Optional.ofNullable(sentence.group(part + "aux")).isPresent() ? BASE : FINITE;
        List<TaggedToken> words = TaggedWording.tokens(sentence.group(part + "verb"));
        return words.getFirst().tags().stream().anyMatch(expected::contains);
    }

    private static String predicate(String part) {
        return "(?:(?<" + part + "aux>doesn't|don't|didn't)\\s+)?(?<" + part + "verb>\\p{L}+)\\s+(?<"
            + part + "object>" + NOUN + ")";
    }
}
