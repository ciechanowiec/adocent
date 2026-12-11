package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.document.engine.RenderedDocument;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a quote whose plus signs reach the page.
 *
 * <p>The plus signs of a quote are delimiters rather than wording, and their whole point is that
 * substitution never runs on what stands between them. A plus that the reader can see means the
 * passthrough never took effect - a space after the opening plus is enough - and the quoted bytes
 * were rewritten before they were shown, so the quotation is no longer the source's own.
 *
 * <p>Nothing in the sources says whether the passthrough took effect, so the rule reads the rendered
 * page and reports at the quote in the sources that the rendered wording came from.
 */
record UnrenderedQuote() implements BuiltInCheck {

    private static final Pattern SPACING = Pattern.compile("\\s+");

    private static final char PLUS = '+';

    private static final char MARK = '"';

    @Override
    public RuleId id() {
        return CitationReading.rule("UnrenderedQuote");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        String shown = collapsed(new RenderedDocument(document.source()).visible());
        String message = WordingCatalog.carried().text(CitationMessage.UNRENDERED_QUOTE, document.language());
        return new CitationReading(parsed)
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream().flatMap(item -> finding(footnote, item, shown, message)))
            .toList();
    }

    private static Stream<Finding> finding(CitedFootnote footnote, CitedItem item, String shown, String message) {
        return item.writtenQuote()
            .map(UnrenderedQuote::undelimited)
            .filter(written -> written.indexOf(PLUS) >= 0)
            .filter(written -> shown.contains(collapsed(written)))
            .stream()
            .map(
                _ -> footnote.found(
                    message,
                    item.quoteOffset().orElse(footnote.start()),
                    item.writtenQuote().map(String::length).orElse(1)
                )
            );
    }

    /*
     * The quotation marks around a quote are converted to typographic marks on the page whether the
     * passthrough took effect or not, so what is looked for is the wording with its plus signs and
     * without the marks that were rewritten.
     */
    private static String undelimited(String written) {
        String bare = written.startsWith(String.valueOf(MARK)) ? written.substring(1) : written;
        return bare.endsWith(String.valueOf(MARK)) ? bare.substring(0, bare.length() - 1) : bare;
    }

    private static String collapsed(CharSequence text) {
        return SPACING.matcher(text).replaceAll(" ").strip();
    }
}
