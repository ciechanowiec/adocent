package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A singular copula after an unambiguously plural Polish noun in a complete simple clause.
 *
 * <p>A nominative noun must have no reading in the other number. This excludes homographs and
 * genitive quantity constructions. The predicate must be a dictionary adjective. Coordinated
 * subjects, pronouns, quotations and clauses with additional words establish no verdict here.
 */
record SubjectVerbAgreement() implements BuiltInCheck {

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final Pattern CLAUSE = Pattern.compile(
        "(?iu)^\\h*(?<subject>\\p{L}+)\\h+(?:nie\\h+)?(?<verb>jest)\\h+"
            + "(?<predicate>\\p{L}+)\\h*[.!]\\h*$"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("SubjectVerbAgreement");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return AuthoredSentence.of(parsed).stream().flatMap(sentence -> in(sentence, language)).toList();
    }

    private static Stream<Finding> in(AuthoredSentence sentence, Language language) {
        return CLAUSE.matcher(sentence.text()).results().filter(SubjectVerbAgreement::mismatch).map(
            match -> sentence.found(
                match.start("verb"), match.end("verb"),
                WordingCatalog.carried().formatted(
                    PolishMessage.COPULA_NUMBER, language, match.group("verb"), match.group("subject")
                )
            )
        );
    }

    private static boolean mismatch(MatchResult match) {
        return READINGS.of(match.group("predicate")).stream().anyMatch(token -> WordReadings.tagged(token, "adj:"))
            && READINGS.of(match.group("subject")).stream().anyMatch(
                token -> WordReadings.tagged(token, "subst:pl:nom:")
            ) && READINGS.of(match.group("subject")).stream().noneMatch(
                token -> WordReadings.tagged(token, "subst:sg:")
            );
    }
}
