package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.stream.Stream;

/**
 * Reports ordinary supplemental information that is enclosed in parentheses.
 *
 * <p>Two constructions establish such information: a complete relative clause, and an aside that
 * opens with a marker of an example, a restatement or another name. The guideline offers separate
 * sentences or omission according to importance. Recognizing the ordinary aside does not decide
 * which alternative retains the author's necessary information.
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
                aside -> sentence.found(
                    aside.start(), aside.end(),
                    "Write the ordinary parenthetical information as a separate sentence if it matters, "
                        + "or omit it if unnecessary"
                )
            )
        ).toList();
    }

    private static List<Aside> asides(AuthoredSentence sentence, Language language) {
        List<MatchResult> relative = language == Language.POLISH
            ? new PolishAside(sentence.text()).information()
            : new RelativeAside(sentence.text()).information().stream().toList();
        return Stream.concat(
            relative.stream().map(match -> new Aside(match.start("aside"), match.end("aside"))),
            new MarkedAside(sentence.text(), language).information().stream()
        ).sorted(Comparator.comparingInt(Aside::start)).toList();
    }
}
