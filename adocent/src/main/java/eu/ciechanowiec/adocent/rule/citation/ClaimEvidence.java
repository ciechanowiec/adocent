package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.term.MediaType;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.rule.citation.signal.ClaimSignals;
import eu.ciechanowiec.adocent.rule.citation.signal.SignalMatch;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The resolved citations attached to one claim segment.
 *
 * <p>Quoted citations remain comparable even when another attached citation is an image. The sole
 * non-comparable form is a segment whose every resolved item is unquoted visual evidence from an
 * entry declared as an image. This keeps malformed, unresolved and mixed evidence fail-closed.
 *
 * @param segment   the claim segment the citations support
 * @param citations the citation definitions after every reuse is resolved
 * @param types     bibliography types keyed by their anchor identifiers
 * @param signals   the inference-signal catalog to compare with
 */
record ClaimEvidence(
    ClaimSegment segment,
    List<CitedFootnote> citations,
    Map<String, SourceType> types,
    ClaimSignals signals
) {

    private static final SourceType IMAGE = MediaType.IMAGE;

    ClaimEvidence {
        citations = List.copyOf(citations);
        types = Map.copyOf(types);
    }

    @Override
    public List<CitedFootnote> citations() {
        return List.copyOf(this.citations);
    }

    @Override
    public Map<String, SourceType> types() {
        return Map.copyOf(this.types);
    }

    boolean cited() {
        return !this.citations.isEmpty();
    }

    boolean inferred() {
        return this.citations.stream().anyMatch(citation -> !citation.direct());
    }

    boolean comparable() {
        return !this.citations.stream().allMatch(this::unquotedImage);
    }

    List<SignalMatch> missing() {
        Set<String> carried = this.carried();
        return this.signals()
            .in(this.segment().claim())
            .stream()
            .filter(signal -> !carried.contains(signal.name()))
            .toList();
    }

    private Set<String> carried() {
        return this.citations.stream().flatMap(citation -> citation.items().stream())
            .map(item -> item.quote().or(item::writtenQuote).orElse(""))
            .flatMap(quote -> this.signals().names(quote).stream()).collect(Collectors.toUnmodifiableSet());
    }

    private boolean unquotedImage(CitedFootnote citation) {
        List<CitedItem> items = citation.items();
        return !items.isEmpty()
            && items.stream().allMatch(
                item -> item.writtenQuote().isEmpty()
                    && item.reference().map(this.types::get).filter(IMAGE::equals).isPresent()
            );
    }
}
