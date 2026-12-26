package eu.ciechanowiec.adocent.rule.prose.fluff;

import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedToken;
import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedWording;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A complete affirmative sentence with an explicit reader and task relation.
 *
 * <p>A gerund alone establishes no task. The narrower activity construction also needs an explicit
 * object and a command to follow instructions. Its adjectives exclude simple and trivial because
 * those can characterize a mathematical structure. Reader completion forms establish effort more
 * directly. Neither form classifies obviousness, pain, minimization or the sufficiency of steps.
 *
 * @param wording the full original sentence, without masked material
 */
record TaskEvaluation(String wording) {

    private static final String LABEL = "(?<decoration>_{1,2}|\\*{1,2}|)(?<label>%s)\\k<decoration>";

    private static final String EASE = LABEL.formatted("easy|simple|straightforward|trivial|effortless");

    private static final String COMPLETION = "(?:complete|finish|perform)";

    private static final String TASK = "(?:the|this|your)\\s+task";

    private static final List<Pattern> READER = List.of(
        sentence("It(?:\\s+is|'s)\\s+" + EASE + "\\s+for\\s+you\\s+to\\s+" + COMPLETION + "\\s+" + TASK),
        sentence(TASK + "\\s+is\\s+" + EASE + "\\s+for\\s+you\\s+to\\s+" + COMPLETION)
    );

    private static final Pattern ACTIVITY = sentence(
        "(?<activity>\\p{L}+ing\\s+(?:the|a|an|your)\\s+\\p{L}+)\\s+is\\s+"
            + LABEL.formatted("easy|straightforward|effortless")
            + "\\s+-\\s+(?:(?:just|simply|merely)\\s+)?follow\\s+the\\s+"
            + "(?:(?:easy|simple|straightforward)\\s+)?(?:steps|process|instructions)"
    );

    private static final int ACTIVITY_WORDS = 3;

    /**
     * Gives the exact adjective in a supported complete construction.
     *
     * @return the original match, or no classification
     */
    Optional<MatchResult> label() {
        return READER.stream().map(pattern -> pattern.matcher(this.wording()))
            .filter(Matcher::matches).map(Matcher::toMatchResult).findFirst().or(this::activity);
    }

    private Optional<MatchResult> activity() {
        Matcher match = ACTIVITY.matcher(this.wording());
        return match.matches() && activity(match.group("activity"))
            ? Optional.of(match.toMatchResult()) : Optional.empty();
    }

    private static boolean activity(String wording) {
        List<TaggedToken> words = TaggedWording.tokens(wording);
        return words.size() == ACTIVITY_WORDS && words.getFirst().tagged("VBG") && words.getLast().tagged("NN");
    }

    private static Pattern sentence(String construction) {
        return Pattern.compile(
            "\\s*" + construction + "[.!]\\s*", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS
        );
    }
}
