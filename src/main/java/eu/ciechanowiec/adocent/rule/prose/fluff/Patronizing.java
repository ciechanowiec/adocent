package eu.ciechanowiec.adocent.rule.prose.fluff;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.languagetool.AnalyzedToken;

/**
 * Rejects a label telling the reader a task is undemanding.
 *
 * <p>The complete affirmative construction supplies the task relation. Native paragraph occurrences
 * retain the complement across wrapping and includes. A diagnostic span alone can be clipped before
 * the words that decide whether the adjective evaluates effort. Protected wording must not disappear
 * into whitespace that joins a new assertion.
 */
public record Patronizing() implements BuiltInCheck {

    private static final String LABEL = "(?<decoration>_{1,2}|\\*{1,2}|)(?<label>%s)\\k<decoration>";

    private static final String EASE = LABEL.formatted("łatwe|proste|banalne|trywialne|nieskomplikowane");

    /*
     * The Polish counterparts of the English task constructions: the task is labeled easy to
     * complete, or completing the task is labeled easy. Either way the task and its completion are
     * both named, which is what makes the label a claim about the reader's task.
     */
    private static final List<Pattern> POLISH = List.of(
        Pattern.compile(
            ProseCorpus.CASELESS + "(?U)^\\s*(?:(?:to|twoje)\\s+)?zadanie\\s+(?:jest|będzie)\\s+" + EASE
                + "\\s+do\\s+(?:wykonania|ukończenia|zrobienia)(?:\\s+dla\\s+(?:ciebie|was|użytkownika))?[.!]\\s*$"
        ),
        Pattern.compile(
            ProseCorpus.CASELESS + "(?U)^\\s*(?:wykonanie|ukończenie|zrobienie)\\s+(?:(?:tego|twojego)\\s+)?zadania"
                + "\\s+(?:jest|będzie)\\s+" + EASE + "(?:\\s+dla\\s+(?:ciebie|was|użytkownika))?[.!]\\s*$"
        )
    );

    /*
     * The Polish counterpart of the English activity construction: an activity and its object are
     * labeled easy, and a command to follow the procedure names the reader's task. Simple, trivial and
     * banal stay out, because they can describe the structure of what is followed rather than effort.
     */
    private static final Pattern ACTIVITY = Pattern.compile(
        ProseCorpus.CASELESS + "(?U)^\\s*(?<activity>\\p{L}+\\s+\\p{L}+)\\s+(?:jest|będzie)\\s+"
            + LABEL.formatted("łatw[yae]|nieskomplikowan[yae]") + "\\s+[-\\u2013]\\s+"
            + "(?:(?:wystarczy|po\\s+prostu|tylko)\\s+)?"
            + "(?:wykonać|wykonaj|postępuj(?:ować)?\\s+(?:zgodnie\\s+z|według))\\s+"
            + "(?:(?:prost|łatw|nieskomplikowan)\\p{L}*\\s+)?(?:procedur|krok|instrukcj|proces)\\p{L}*[.!]\\s*$"
    );

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final Pattern GENITIVE = Pattern.compile("(?:^|[:.])gen(?:$|[:.])");

    @Override
    public RuleId id() {
        return ProseReading.rule("Patronizing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        boolean polish = language == Language.POLISH;
        return AuthoredSentence.of(parsed).stream()
            .flatMap(sentence -> labels(sentence, polish).map(match -> finding(sentence, match, language)))
            .toList();
    }

    private static Stream<MatchResult> labels(AuthoredSentence sentence, boolean polish) {
        return polish
            ? Stream.concat(
                POLISH.stream().flatMap(pattern -> pattern.matcher(sentence.text()).results()),
                ACTIVITY.matcher(sentence.text()).results().filter(match -> activity(match.group("activity")))
            )
            : new TaskEvaluation(sentence.text()).label().stream();
    }

    /*
     * The dictionary establishes the activity as a noun followed by its object in the genitive, as in
     * zwrot paczki, so a subject that names no activity and its object establishes no task.
     */
    private static boolean activity(String wording) {
        List<String> words = WORD.matcher(wording).results().map(MatchResult::group).toList();
        return READINGS.of(words.getFirst()).stream().anyMatch(
            reading -> WordReadings.tagged(reading, "subst") || WordReadings.tagged(reading, "ger")
        ) && READINGS.of(words.getLast()).stream().anyMatch(
            reading -> WordReadings.tagged(reading, "subst") && genitive(reading)
        );
    }

    private static boolean genitive(AnalyzedToken reading) {
        return Optional.ofNullable(reading.getPOSTag()).filter(tag -> GENITIVE.matcher(tag).find()).isPresent();
    }

    private static Finding finding(AuthoredSentence sentence, MatchResult match, Language language) {
        return sentence.found(
            match.start("label"), match.end("label"),
            WordingCatalog.carried().formatted(ProseMessage.PATRONIZING, language, match.group("label"))
        );
    }
}
