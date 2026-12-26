package eu.ciechanowiec.adocent.rule.prose.grammar;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Rejects complete ordinary noun constructions that can express their action with a direct verb.
 *
 * <p>The noun location lets the existing name protection retain a declared action name. The advice
 * concerns the complete construction, so replacing just that noun would be an invalid edit.
 */
public record BuriedVerb() implements BuiltInCheck {

    private static final Map<String, String> DIRECT = new LexicalCorpus("english/action-constructions").actions()
        .stream().collect(
            Collectors.toUnmodifiableMap(action -> action.noun().word(), action -> action.noun().replacement())
        );

    private static final Pattern GAPS = Pattern.compile("\\s+");

    @Override
    public RuleId id() {
        return ProseReading.rule("BuriedVerb");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        if (parsed.document().language() == Language.POLISH) {
            return AuthoredSentence.worded(parsed).stream()
                .flatMap(worded -> new PolishLightVerbs(worded).found()).toList();
        }
        return AuthoredSentence.of(parsed).stream().flatMap(BuriedVerb::english).toList();
    }

    private static Stream<Finding> english(AuthoredSentence sentence) {
        return new DirectWording(sentence.text()).actions().stream().map(match -> found(sentence, match));
    }

    private static Finding found(AuthoredSentence sentence, MatchResult match) {
        return sentence.found(
            match.start("noun"), match.end("noun"),
            WordingCatalog.carried().formatted(
                ProseSentenceMessage.BURIED_VERB, Language.ENGLISH, GAPS.matcher(match.group("phrase")).replaceAll(" "),
                Objects.requireNonNull(DIRECT.get(match.group("noun").toLowerCase(Locale.ROOT)))
            )
        );
    }
}
