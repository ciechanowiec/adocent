package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.CitedItem;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Rejects a quote written without both pairs of its delimiters.
 *
 * <p>A quote is written between a quotation mark, a plus sign, the wording, a plus sign and a
 * quotation mark, and each mark carries a duty of its own. The quotation marks show the wording as
 * the source's rather than the author's, which is also what keeps the rules on the author's language
 * off it. The plus signs keep the bytes exact, so that the quote can be searched in the archived
 * source byte for byte rather than after substitution has rewritten its dashes and symbols.
 */
record QuoteDelimiters() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return CitationReading.rule("QuoteDelimiters");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new CitationReading(parsed)
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream().flatMap(item -> finding(footnote, item)))
            .toList();
    }

    private static Stream<Finding> finding(CitedFootnote footnote, CitedItem item) {
        return item.writtenQuote()
            .filter(_ -> item.quote().filter(quote -> !quote.isBlank()).isEmpty())
            .stream()
            .map(
                written -> footnote.found(
                    "The quote is written as %s rather than between the paired \"+ and +\" delimiters"
                        .formatted(written),
                    item.quoteOffset().orElse(footnote.start()),
                    written.length()
                )
            );
    }
}
