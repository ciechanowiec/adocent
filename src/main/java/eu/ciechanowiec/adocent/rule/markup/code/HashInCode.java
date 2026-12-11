package eu.ciechanowiec.adocent.rule.markup.code;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects an odd number of highlighting hash characters inside a monospaced span.
 *
 * <p>A hash character written there as a character of the content is read as a highlight delimiter
 * and pairs with a hash character elsewhere in the paragraph, as {@link FormattingMarkInCode}
 * describes. A span naming the hash characters of a language mark, such as {@code `#`} and
 * {@code `##`}, is the usual victim.
 */
record HashInCode() implements BuiltInCheck {

    private static final FormattingMarkInCode HASH = new FormattingMarkInCode('#');

    @Override
    public RuleId id() {
        return MarkupReading.rule("HashInCode");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(MarkupCodeMessage.ODD_HASHES, parsed.document().language());
        return HASH.odd(parsed)
            .stream()
            .map(span -> new Finding(span.line().at(span.column()), message, Optional.empty()))
            .toList();
    }
}
