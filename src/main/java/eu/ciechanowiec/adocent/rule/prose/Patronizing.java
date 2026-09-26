package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import java.util.List;
import java.util.regex.MatchResult;

/**
 * Rejects a label telling the reader a task is undemanding.
 *
 * <p>The complete affirmative construction supplies the task relation. Native paragraph occurrences
 * retain the complement across wrapping and includes. A diagnostic span alone can be clipped before
 * the words that decide whether the adjective evaluates effort. Protected wording must not disappear
 * into whitespace that joins a new assertion.
 */
record Patronizing() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ProseReading.rule("Patronizing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return AuthoredSentence.of(parsed).stream()
            .flatMap(
                sentence -> new TaskEvaluation(sentence.text()).label().stream().map(match -> finding(sentence, match))
            )
            .toList();
    }

    private static Finding finding(AuthoredSentence sentence, MatchResult match) {
        return sentence.found(
            match.start("label"), match.end("label"),
            "'%s' tells the reader the task is undemanding instead of stating the steps".formatted(
                match.group("label")
            )
        );
    }
}
