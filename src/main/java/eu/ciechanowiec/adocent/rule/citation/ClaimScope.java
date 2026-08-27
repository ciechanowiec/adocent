package eu.ciechanowiec.adocent.rule.citation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The claims of one document, each read against the wording its own sources carry.
 *
 * <p>Two rules ask the same question of a document and act on the answer differently. A claim states
 * something its footnote attributes to a source, and a signal the claim states that no quote of that
 * source states is content the author added. The comparison is the same for both rules, so it is
 * made once here and each rule decides what to do with the signals that came back.
 *
 * <p>Three narrowings hold for both rules. A footnote that cites nothing is not a citation, so a
 * claim carrying an ordinary footnote is left alone, because no rule of the guideline restricts what
 * an ordinary footnote may be attached to. A footnote that opens with the inference prefix has
 * already declared its claim an inference, so its claim is not compared. A footnote written as a
 * reuse carries no wording of its own, and is compared against the quotes of the footnote it reuses,
 * which is also how a reuse of an inference is left alone.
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
        Map<String, Set<String>> defined = this.defined();
        return this.reading()
            .footnotes()
            .stream()
            .filter(footnote -> cited(footnote, defined))
            .map(footnote -> new UnsupportedClaim(footnote, this.missing(footnote, defined)))
            .filter(claim -> !claim.missing().isEmpty())
            .toList();
    }

    /*
     * What every footnote that defines a citation quotes, kept by the identifier a reuse names it
     * by. A footnote that declares its own claim an inference is left out, so that a reuse of it is
     * left alone in the same way the definition is.
     */
    private Map<String, Set<String>> defined() {
        return Map.copyOf(
            this.reading()
                .citations()
                .stream()
                .filter(footnote -> !footnote.inferred())
                .filter(footnote -> !footnote.identifier().isBlank())
                .collect(
                    Collectors.toMap(CitedFootnote::identifier, this::carried, (first, _) -> first)
                )
        );
    }

    private static boolean cited(CitedFootnote footnote, Map<String, Set<String>> defined) {
        boolean resolved = footnote.reuse()
            ? defined.containsKey(footnote.identifier())
            : footnote.citation();
        return resolved && !footnote.inferred();
    }

    private List<SignalMatch> missing(CitedFootnote footnote, Map<String, Set<String>> defined) {
        Set<String> carried = footnote.reuse()
            ? defined.getOrDefault(footnote.identifier(), Set.of())
            : this.carried(footnote);
        return this.signals()
            .in(footnote.claim())
            .stream()
            .filter(signal -> !carried.contains(signal.name()))
            .toList();
    }

    /*
     * The signals every quote of the footnote carries. A quote written without its delimiters is
     * read as the wording it was written with, so that a document failing the delimiter rule is not
     * also told that everything it quotes is unsupported.
     */
    private Set<String> carried(CitedFootnote footnote) {
        return this.signals()
            .names(
                footnote.items()
                    .stream()
                    .map(item -> item.quote().or(item::writtenQuote).orElse(""))
                    .collect(Collectors.joining(" "))
            );
    }
}
