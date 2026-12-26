package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.AuthoredSourceFields;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.notation.DateLeadInForm;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A written Polish date needs only its preposition, without the redundant word for day.
 */
record DateLeadIn() implements BuiltInCheck {

    private static final List<DateLeadInForm> FORMS = PolishLegalNotation.dateLeadIns();

    private static final Pattern PHRASE = Pattern.compile(
        "(?iuU)(?<![\\p{L}\\p{M}\\p{N}_])(?<lead>"
            + FORMS.stream().map(form -> Pattern.quote(form.form()).replace(" ", "\\E\\s+\\Q"))
                .collect(Collectors.joining("|"))
            + ")(?<gap>\\s+)(?<date>" + DateNotation.polishDayPattern() + ")"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("DateLeadIn");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        Stream<Finding> located = Stream.concat(
            LegalReferenceWording.includingSourceFields(parsed).stream(),
            LegalReferenceWording.authoredLocators(parsed)
        ).flatMap(wording -> findings(wording, language));
        return Stream.concat(located, unlocated(parsed, language)).distinct().toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording, Language language) {
        return matches(wording.text()).map(
            match -> new Finding(
                wording.span(match.start(), match.end()), message(match, language), replacement(wording, match)
            )
        );
    }

    private static Stream<Finding> unlocated(ParsedDocument parsed, Language language) {
        AuthoredSourceFields metadata = new AuthoredSourceFields(parsed);
        AuthorWording author = metadata.author();
        return metadata.unlocated().stream().flatMap(
            field -> matches(author.inlineAcrossLanguages(field.value())).map(
                match -> new Finding(
                    field.line().span(), WordingCatalog.carried().formatted(
                        CommonMessage.FIELD, language, field.key(), message(match, language)
                    ), Optional.empty()
                )
            )
        );
    }

    private static Stream<MatchResult> matches(String text) {
        return PHRASE.matcher(new LegalQuotedWording(text).masked()).results();
    }

    private static String canonical(MatchResult match) {
        String lead = match.group("lead").replaceAll("(?U)\\s+", " ");
        String shortForm = FORMS.stream().filter(form -> form.form().equalsIgnoreCase(lead))
            .map(DateLeadInForm::canonical).findFirst().orElseThrow();
        return Character.isUpperCase(lead.charAt(0))
            ? Character.toUpperCase(shortForm.charAt(0)) + shortForm.substring(1) : shortForm;
    }

    private static String message(MatchResult match, Language language) {
        String corrected = canonical(match) + match.group("gap") + match.group("date");
        return WordingCatalog.carried().formatted(LegalProseWording.DATE_LEAD_IN, language, corrected, match.group());
    }

    private static Optional<String> replacement(LegalReferenceWording wording, MatchResult match) {
        String raw = wording.source().raw();
        String lead = raw.substring(wording.offset() + match.start(), wording.offset() + match.end("lead"));
        return lead.equals(match.group("lead")) ? Optional.of(
            canonical(match) + raw.substring(wording.offset() + match.end("lead"), wording.offset() + match.end())
        ) : Optional.empty();
    }
}
