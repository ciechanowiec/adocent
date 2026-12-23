package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.document.inline.DelimitedQuote;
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
 *
 * <p>The language role of a quote stands around the plus signs. Between them it is no markup, and the
 * page shows it as text, so a role written there around the whole quote is rejected as well.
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
                    said(written, language),
                    item.quoteOffset().orElse(footnote.start()),
                    written.length()
                )
            );
    }

    private static String said(String written, Language language) {
        WordingCatalog wording = WordingCatalog.carried();
        return DelimitedQuote.corrected(written)
            .map(corrected -> wording.formatted(CitationMessage.ENCLOSED_ROLE, language, corrected))
            .orElseGet(() -> wording.formatted(CitationMessage.QUOTE_DELIMITERS, language, written));
    }
}
