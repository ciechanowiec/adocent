package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.LegalProseWording;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.notation.JournalReference;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.notation.PromulgationPhrase;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.stream.Stream;

/**
 * Polish journal addresses follow the shared source contract and name amendments in source records.
 */
record PromulgationReference() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return PolishChecks.rule("PromulgationReference");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return Stream.concat(LegalReferenceWording.in(parsed).stream(), LegalReferenceWording.locators(parsed))
            .flatMap(PromulgationReference::findings).distinct().toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording) {
        String text = new LegalQuotedWording(wording.text()).masked();
        JournalReferences journals = new JournalReferences(text);
        Stream<Finding> addresses = journals.references().stream().filter(reference -> !reference.canonical())
            .map(reference -> address(wording, reference));
        Stream<Finding> phrases = PolishLegalNotation.promulgationPhrases().stream().flatMap(
            phrase -> phrase.pattern().matcher(text).results()
                .filter(match -> phrase.canonical().isEmpty() || !journals.contains(match.start(), match.end()))
                .map(match -> phrase(wording, phrase, match))
        );
        return Stream.concat(addresses, phrases);
    }

    private static Finding address(LegalReferenceWording wording, JournalReference reference) {
        MatchResult match = reference.match();
        Optional<String> correction = reference.journal().corrected(match.group());
        String forms = correction.orElseGet(() -> String.join("; ", reference.journal().forms(match.group())));
        String message = WordingCatalog.carried().text(LegalProseWording.JOURNAL_FORM, Language.POLISH)
            .formatted(forms);
        return new Finding(wording.span(match.start(), match.end()), message, correction);
    }

    private static Finding phrase(LegalReferenceWording wording, PromulgationPhrase phrase, MatchResult match) {
        String message = WordingCatalog.carried().text(phrase.reason(), Language.POLISH)
            .formatted(phrase.canonical().orElse(match.group()));
        return new Finding(wording.span(match.start(), match.end()), message, phrase.canonical());
    }
}
