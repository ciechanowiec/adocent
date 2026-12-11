package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishActMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Common legal forms and proper title heads follow the case declared in the shared source catalog.
 */
record ActTypeCase() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return PolishChecks.rule("ActTypeCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<ActOccurrence> introductions = new ActOccurrences(parsed).all().stream()
            .filter(occurrence -> occurrence.introduction().isPresent()).toList();
        Language language = parsed.document().language();
        return LegalReferenceWording.in(parsed).stream()
            .flatMap(wording -> findings(wording, introductions, language)).distinct().toList();
    }

    private static Stream<Finding> findings(
        LegalReferenceWording wording, List<ActOccurrence> introductions, Language language
    ) {
        ActTitles titles = new ActTitles(wording.text());
        return titles.heads().stream().filter(
            head -> titles.title(head) || introductions.stream()
                .filter(occurrence -> occurrence.wording().equals(wording))
                .anyMatch(occurrence -> occurrence.introduction().orElseThrow().start() == head.first().start())
        ).flatMap(head -> finding(wording, head, language).stream());
    }

    private static Optional<Finding> finding(LegalReferenceWording wording, ActHeadSpan head, Language language) {
        String written = head.first().group();
        boolean upper = head.head().proper() || SentenceOpening.at(wording, head.first().start());
        String first = written.substring(0, 1);
        String canonical = (upper ? first.toUpperCase(Locale.ROOT) : first.toLowerCase(Locale.ROOT)) + written
            .substring(1);
        return written.equals(canonical) ? Optional.empty() : Optional.of(
            new Finding(
                wording.span(head.first().start(), head.first().end()),
                WordingCatalog.carried().formatted(PolishActMessage.ACT_TYPE_HEAD, language, canonical, written),
                Optional.of(canonical)
            )
        );
    }
}
