package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import java.util.List;
import java.util.regex.MatchResult;

/**
 * Reports ordinary supplemental information that is enclosed in parentheses.
 *
 * <p>The guideline offers separate sentences or omission according to importance. Recognizing the
 * ordinary aside does not decide which alternative retains the author's necessary information.
 */
record ParentheticalInformation() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ProseReading.rule("ParentheticalInformation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return AuthoredSentence.of(parsed).stream().flatMap(
            sentence -> asides(sentence, parsed.document().language()).stream().map(
                match -> sentence.found(
                    match.start("aside"), match.end("aside"),
                    "Write the ordinary parenthetical information as a separate sentence if it matters, "
                        + "or omit it if unnecessary"
                )
            )
        ).toList();
    }

    private static List<MatchResult> asides(AuthoredSentence sentence, Language language) {
        return language == Language.POLISH
            ? new PolishAside(sentence.text()).information()
            : new RelativeAside(sentence.text()).information().stream().toList();
    }
}
