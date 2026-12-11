package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
        Language language = parsed.document().language();
        return new CitationReading(parsed)
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream().flatMap(item -> finding(footnote, item, language)))
            .toList();
    }

    private static Stream<Finding> finding(CitedFootnote footnote, CitedItem item, Language language) {
        return item.writtenQuote()
            .filter(_ -> item.quote().filter(quote -> !quote.isBlank()).isEmpty())
            .stream()
            .map(
                written -> footnote.found(
                    WordingCatalog.carried().formatted(CitationMessage.QUOTE_DELIMITERS, language, written),
                    item.quoteOffset().orElse(footnote.start()),
                    written.length()
                )
            );
    }
}
