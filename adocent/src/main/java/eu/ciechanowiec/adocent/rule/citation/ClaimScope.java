package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.rule.citation.signal.ClaimSignals;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The claims of one document, each read against the wording its own sources carry.
 *
 * <p>Two rules ask the same question of a document and act on the answer differently. A claim states
 * something its footnote attributes to a source, and a signal the claim states that no quote of that
 * source states is content the author added. The comparison is the same for both rules, so it is
 * made once here and each rule decides what to do with the signals that came back.
 *
 * <p>Three narrowings hold for both rules. A claim segment that cites nothing is left alone. A
 * segment with any resolved citation carrying the inference prefix has already declared itself an
 * inference. A segment supported only by unquoted image citations has no source wording to compare,
 * and is left to the source rules that verify those entries and references. Every other segment is
 * compared against the combined quotes of all its resolved citations.
 *
 * @param reading the document to read the claims of
 * @param signals the catalog the claims are read for
 */
record ClaimScope(CitationReading reading, ClaimSignals signals) {

    /**
     * Gives every claim that states a signal none of its own quotes states.
     *
     * @return the claims, in the order their footnotes are written
     */
    List<UnsupportedClaim> unsupported() {
        Map<String, CitedFootnote> definitions = this.reading().definitions();
        Map<String, SourceType> types = this.types();
        return ClaimSegment.in(this.reading().footnotes())
            .stream()
            .map(segment -> this.evidence(segment, definitions, types))
            .filter(ClaimEvidence::cited)
            .filter(evidence -> !evidence.inferred())
            .filter(ClaimEvidence::comparable)
            .map(evidence -> new UnsupportedClaim(evidence.segment(), evidence.missing()))
            .filter(claim -> !claim.missing().isEmpty())
            .toList();
    }

    private Map<String, SourceType> types() {
        return this.reading()
            .document()
            .markup()
            .bibliography()
            .stream()
            .filter(entry -> entry.type().isPresent())
            .collect(
                Collectors.toUnmodifiableMap(
                    entry -> entry.anchor().id(),
                    entry -> entry.type().orElseThrow(),
                    (first, _) -> first
                )
            );
    }

    private ClaimEvidence evidence(
        ClaimSegment segment,
        Map<String, CitedFootnote> definitions,
        Map<String, SourceType> types
    ) {
        List<CitedFootnote> citations = segment.footnotes()
            .stream()
            .map(footnote -> footnote.resolved(definitions))
            .flatMap(Optional::stream)
            .toList();
        return new ClaimEvidence(segment, citations, types, this.signals());
    }
}
