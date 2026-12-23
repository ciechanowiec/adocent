package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.Comparator;

/**
 * A citation body prepared for export without changing its author's source.
 *
 * <p>Only recognized quotation spans consume the closing-bracket escape. Literal quotation
 * preparation shields every other character while rendering recognized legal-unit superscripts.
 *
 * @param body      the original citation body
 * @param bodyStart its offset in the source being prepared
 * @param labels    the bibliography labels required by the chosen export route
 */
record CitationText(String body, int bodyStart, LabeledReferences labels) {

    CitationText(CitedFootnote footnote, LabeledReferences labels) {
        this(footnote.body(), footnote.bodyStart(), labels);
    }

    /**
     * Gives the body with display escapes consumed and actual item references labeled.
     *
     * @return the derived citation body
     */
    String prepared() {
        StringBuilder built = new StringBuilder(this.body());
        CitedFootnote.items(this.body(), this.bodyStart()).stream().sorted(
            Comparator.comparingInt(CitedItem::offset).reversed()
        ).forEach(item -> this.replace(built, item));
        return built.toString();
    }

    private void replace(StringBuilder built, CitedItem item) {
        int offset = item.offset() - this.bodyStart();
        built.replace(offset, offset + item.written().length(), this.labels().in(item, displayed(item)));
    }

    private static String displayed(CitedItem item) {
        return item.delimited().map(
            quote -> item.written().substring(0, item.quoteOffset().orElseThrow() - item.offset())
                + quote.around(new LiteralQuotation(quote.wording().replace("\\]", "]")).prepared())
        ).orElse(item.written());
    }
}
