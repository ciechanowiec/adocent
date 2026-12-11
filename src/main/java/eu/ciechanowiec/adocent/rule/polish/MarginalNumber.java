package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Polish publication citations identify the consulted page instead of a marginal number.
 */
record MarginalNumber() implements BuiltInCheck {

    private static final Pattern LOCATOR = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{M}\\p{N}_])"
            + PolishLegalNotation.alternatives(PolishLegalNotation.rejectedLocators())
            + "\\s+[0-9]+(?![\\p{L}\\p{M}\\p{N}_])"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("MarginalNumber");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return Stream.concat(LegalReferenceWording.in(parsed).stream(), LegalReferenceWording.locators(parsed))
            .flatMap(wording -> findings(wording, parsed.document().language())).distinct().toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording, Language language) {
        return LOCATOR.matcher(new LegalQuotedWording(wording.text()).masked()).results().map(
            match -> new Finding(
                wording.span(match.start(), match.end()),
                WordingCatalog.carried().text(LegalProseWording.MARGINAL_NUMBER, language),
                Optional.empty()
            )
        );
    }
}
