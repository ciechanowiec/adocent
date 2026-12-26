package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Objects to an acronym written with a period between its letters.
 *
 * <p>The letters are matched as uppercase letters of any alphabet rather than the twenty-six of the
 * English one. The rule applies to a document in either language, so it has to recognize an acronym
 * written in either alphabet.
 */
record AcronymPeriods() implements BuiltInCheck {

    private static final Pattern DOTTED = Pattern.compile("(?U)\\b(?:\\p{Lu}\\.){3,}");

    private static final Pattern CONTINUATION = Pattern.compile("[\\p{L}\\p{N}_]");

    @Override
    public RuleId id() {
        return ConventionChecks.rule("AcronymPeriods");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return new Wording(parsed).lines().stream().flatMap(
            line -> DOTTED.matcher(line.wording()).results()
                .filter(match -> !companyForm(line.wording(), match))
                .map(
                    match -> line.found(
                        match, WordingCatalog.carried().formatted(
                            ConventionMessage.ACRONYM_PERIODS, language, match.group()
                        )
                    )
                )
        ).toList();
    }

    private static boolean companyForm(String text, MatchResult match) {
        return PolishLegalNotation.companyAbbreviations().contains(match.group())
            && !CONTINUATION.matcher(text).region(match.end(), text.length()).lookingAt();
    }
}
