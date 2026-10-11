package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.CitedItem;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.MediaType;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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

    private static final String MESSAGE
        = "The source item is not written as \"<<id>>, LOCATOR: quote\", with the items separated by "
            + "\"; \" and a \"]\" inside a quote escaped as \"\\]\"";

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
        Stream<Finding> forms = footnotes.stream().flatMap(
            footnote -> Stream.concat(declared(footnote, definitions).stream(), malformed(footnote, images).stream())
        );
        return Stream.concat(forms, adjacent(footnotes, definitions)).toList();
    }

    private static Optional<Finding> declared(CitedFootnote footnote, Map<String, CitedFootnote> definitions) {
        Optional<CitedFootnote> first = Optional.ofNullable(definitions.get(footnote.identifier()));
        if (footnote.reuse()) {
            return reused(footnote, first);
        }
        return first.filter(_ -> !footnote.identifier().isBlank())
            .filter(definition -> definition.start() < footnote.start())
            .filter(definition -> definition.citation() || footnote.citation())
            .map(
                _ -> footnote.found(
                    ("The citation footnote \"%s\" is defined a second time, where a later citation of it "
                        + "is written \"footnote:%s[]\" with empty brackets")
                        .formatted(footnote.identifier(), footnote.identifier())
                )
            );
    }

    private static Optional<Finding> reused(CitedFootnote footnote, Optional<CitedFootnote> first) {
        boolean known = footnote.identifier().isBlank()
            || first.filter(definition -> definition.start() < footnote.start()).isPresent();
        return known ? Optional.empty() : Optional.of(
            footnote.found("The footnote \"%s\" is reused before it is defined".formatted(footnote.identifier()))
        );
    }

    private static Optional<Finding> malformed(CitedFootnote footnote, Set<String> images) {
        return Stream.of(footnote).filter(CitedFootnote::citation).flatMap(citation -> citation.items().stream())
            .filter(item -> !item.formed() || missingQuote(item, images))
            .findFirst()
            .map(item -> footnote.found(MESSAGE, item.offset(), item.written().length()));
    }

    private static boolean missingQuote(CitedItem item, Set<String> images) {
        return item.writtenQuote().isEmpty() && item.reference().filter(images::contains).isEmpty();
    }

    private static Stream<Finding> adjacent(
        List<CitedFootnote> footnotes, Map<String, CitedFootnote> definitions
    ) {
        return ClaimSegment.in(footnotes).stream().flatMap(
            segment -> segment.footnotes().stream()
                .filter(footnote -> footnote.resolved(definitions).isPresent()).skip(1)
                .map(footnote -> footnote.found("Combine the sources supporting this claim in one citation footnote"))
        );
    }
}
