package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Introduces short names directly in parentheses, without redundant introductory wording.
 */
record DefinitionForm() implements BuiltInCheck {

    private static final String SHORT = "(?<short>\\p{L}(?:\\.\\p{L})+\\.?|" + DefinitionSyntax.NAME + ")";

    @Override
    public RuleId id() {
        return PolishChecks.rule("DefinitionForm");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return LegalReferenceWording.in(parsed).stream().flatMap(wording -> findings(wording, language)).toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording, Language language) {
        return PolishLegalNotation.introductionPatterns().stream()
            .flatMap(
                pattern -> Pattern.compile("(?Ui)" + pattern.replace("{short}", SHORT))
                    .matcher(wording.text()).results()
            ).filter(match -> DefinitionSyntax.outsideQuotation(wording.text(), match))
            .map(match -> finding(wording, match, language));
    }

    private static Finding finding(LegalReferenceWording wording, MatchResult match, Language language) {
        String name = match.group("short");
        boolean act = new ActTitles(wording.text()).before(match.start()).isPresent()
            && name.matches("\\p{L}(?:\\.\\p{L})+\\.?|\\p{Lu}{2,}");
        Optional<String> canonical = act ? Optional.of(ActAbbreviationCandidate.canonical(name)) : canonicalName(name);
        Optional<String> replacement = canonical.map(form -> "(" + form + ")");
        return new Finding(
            wording.span(match.start(), match.end()),
            replacement.map(form -> WordingCatalog.carried().formatted(PolishMessage.DEFINITION_DIRECT, language, form))
                .orElse(WordingCatalog.carried().text(PolishMessage.DEFINITION_NOMINATIVE, language)),
            replacement
        );
    }

    private static Optional<String> canonicalName(String name) {
        return name.contains(".") ? Optional.of(name) : DefinitionSyntax.canonical(name);
    }
}
