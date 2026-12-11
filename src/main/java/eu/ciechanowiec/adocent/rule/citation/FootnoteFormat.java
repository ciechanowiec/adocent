package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.MediaType;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Checks citation item form, named definition order and separate markers on one claim.
 *
 * <p>Every source item needs a locator. A non-image source also needs wording to quote. An image
 * may support a visual fact without wording, but its type alone cannot establish that semantic
 * exception. The check preserves that permission without claiming to verify visual support.
 */
record FootnoteFormat() implements BuiltInCheck {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    @Override
    public RuleId id() {
        return CitationReading.rule("FootnoteFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        CitationReading reading = new CitationReading(parsed);
        Map<String, CitedFootnote> definitions = reading.definitions();
        Set<String> images = document.markup().bibliography().stream()
            .filter(entry -> entry.type().filter(MediaType.IMAGE::equals).isPresent())
            .map(entry -> entry.anchor().id()).collect(Collectors.toUnmodifiableSet());
        List<CitedFootnote> footnotes = reading.footnotes();
        Language language = document.language();
        Stream<Finding> forms = footnotes.stream().flatMap(
            footnote -> Stream.concat(
                declared(footnote, definitions, language).stream(), malformed(footnote, images, language).stream()
            )
        );
        return Stream.concat(forms, adjacent(footnotes, definitions, language)).toList();
    }

    private static Optional<Finding> declared(
        CitedFootnote footnote, Map<String, CitedFootnote> definitions, Language language
    ) {
        Optional<CitedFootnote> first = Optional.ofNullable(definitions.get(footnote.identifier()));
        if (footnote.reuse()) {
            return reused(footnote, first, language);
        }
        return first.filter(_ -> !footnote.identifier().isBlank())
            .filter(definition -> definition.start() < footnote.start())
            .filter(definition -> definition.citation() || footnote.citation())
            .map(
                _ -> footnote.found(
                    WORDING.formatted(
                        CitationMessage.DEFINED_TWICE, language, footnote.identifier(), footnote.identifier()
                    )
                )
            );
    }

    private static Optional<Finding> reused(
        CitedFootnote footnote, Optional<CitedFootnote> first, Language language
    ) {
        boolean known = footnote.identifier().isBlank()
            || first.filter(definition -> definition.start() < footnote.start()).isPresent();
        return known ? Optional.empty() : Optional.of(
            footnote.found(WORDING.formatted(CitationMessage.REUSED_EARLY, language, footnote.identifier()))
        );
    }

    private static Optional<Finding> malformed(CitedFootnote footnote, Set<String> images, Language language) {
        return Stream.of(footnote).filter(CitedFootnote::citation).flatMap(citation -> citation.items().stream())
            .filter(item -> !item.formed() || missingQuote(item, images))
            .findFirst()
            .map(
                item -> footnote.found(
                    WORDING.text(CitationMessage.ITEM_FORM, language), item.offset(), item.written().length()
                )
            );
    }

    private static boolean missingQuote(CitedItem item, Set<String> images) {
        return item.writtenQuote().isEmpty() && item.reference().filter(images::contains).isEmpty();
    }

    private static Stream<Finding> adjacent(
        List<CitedFootnote> footnotes, Map<String, CitedFootnote> definitions, Language language
    ) {
        return ClaimSegment.in(footnotes).stream().flatMap(
            segment -> segment.footnotes().stream()
                .filter(footnote -> footnote.resolved(definitions).isPresent()).skip(1)
                .map(footnote -> footnote.found(WORDING.text(CitationMessage.SEPARATE_FOOTNOTES, language)))
        );
    }
}
