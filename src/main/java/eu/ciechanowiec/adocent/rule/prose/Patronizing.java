package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a label telling the reader a task is undemanding.
 *
 * <p>The complete affirmative construction supplies the task relation. Native paragraph occurrences
 * retain the complement across wrapping and includes. A diagnostic span alone can be clipped before
 * the words that decide whether the adjective evaluates effort. Protected wording must not disappear
 * into whitespace that joins a new assertion.
 */
record Patronizing() implements BuiltInCheck {

    private static final String LABEL = "(?<label>łatwe|proste|banalne|trywialne|nieskomplikowane)";

    /*
     * The Polish counterparts of the English task constructions: the task is labeled easy to
     * complete, or completing the task is labeled easy. Either way the task and its completion are
     * both named, which is what makes the label a claim about the reader's task.
     */
    private static final List<Pattern> POLISH = List.of(
        Pattern.compile(
            "^\\s*(?:(?:to|twoje)\\s+)?zadanie\\s+(?:jest|będzie)\\s+" + LABEL
                + "\\s+do\\s+(?:wykonania|ukończenia|zrobienia)(?:\\s+dla\\s+(?:ciebie|was|użytkownika))?[.!]\\s*$",
            ProseCorpus.CASELESS
        ),
        Pattern.compile(
            "^\\s*(?:wykonanie|ukończenie|zrobienie)\\s+(?:(?:tego|twojego)\\s+)?zadania\\s+(?:jest|będzie)\\s+"
                + LABEL + "(?:\\s+dla\\s+(?:ciebie|was|użytkownika))?[.!]\\s*$",
            ProseCorpus.CASELESS
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Patronizing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        boolean polish = parsed.document().language() == Language.POLISH;
        return AuthoredSentence.of(parsed).stream()
            .flatMap(sentence -> labels(sentence, polish).map(match -> finding(sentence, match)))
            .toList();
    }

    private static Stream<MatchResult> labels(AuthoredSentence sentence, boolean polish) {
        return polish
            ? POLISH.stream().flatMap(pattern -> pattern.matcher(sentence.text()).results())
            : new TaskEvaluation(sentence.text()).label().stream();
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
