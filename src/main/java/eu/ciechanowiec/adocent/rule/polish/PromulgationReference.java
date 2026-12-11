package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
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

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    @Override
    public RuleId id() {
        return PolishChecks.rule("PromulgationReference");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return Stream.concat(LegalReferenceWording.in(parsed).stream(), LegalReferenceWording.locators(parsed))
            .flatMap(wording -> findings(wording, parsed.document().language())).distinct().toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording, Language language) {
        String text = new LegalQuotedWording(wording.text()).masked();
        JournalReferences journals = new JournalReferences(text);
        Stream<Finding> addresses = journals.references().stream().filter(reference -> !reference.canonical())
            .map(reference -> address(wording, reference, language));
        Stream<Finding> phrases = PolishLegalNotation.promulgationPhrases().stream().flatMap(
            phrase -> phrase.pattern().matcher(text).results()
                .filter(match -> phrase.canonical().isEmpty() || !journals.contains(match.start(), match.end()))
                .map(match -> phrase(wording, phrase, match, language))
        );
        return Stream.concat(addresses, phrases);
    }

    /*
     * A repair names the one address it writes. Without one, the message names the forms that would
     * satisfy the address, and an issue number written for a year without numbered issues is named too.
     */
    private static Finding address(LegalReferenceWording wording, JournalReference reference, Language language) {
        MatchResult match = reference.match();
        Optional<String> correction = reference.journal().corrected(match.group());
        List<String> forms = reference.journal().forms(match.group());
        String form = correction.map(address -> WORDING.formatted(LegalProseWording.JOURNAL_ADDRESS, language, address))
            .orElseGet(
                () -> WORDING.formatted(
                    forms.size() == 1 ? LegalProseWording.JOURNAL_FORM : LegalProseWording.JOURNAL_FORMS, language,
                    String.join("', '", forms)
                )
            );
        String message = reference.unnumberedIssue() ? form + " " + WORDING.text(
            LegalProseWording.JOURNAL_ISSUE, language
        )
            : form;
        return new Finding(wording.span(match.start(), match.end()), message, correction);
    }

    private static Finding phrase(
        LegalReferenceWording wording, PromulgationPhrase phrase, MatchResult match, Language language
    ) {
        String message = WORDING.formatted(phrase.reason(), language, phrase.canonical().orElse(match.group()));
        return new Finding(wording.span(match.start(), match.end()), message, phrase.canonical());
    }
}
