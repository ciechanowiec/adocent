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
 * Rejects an odd number of bolding asterisks inside a monospaced span.
 *
 * <p>An asterisk written there as a character of the content is read as a bold delimiter and pairs
 * with an asterisk elsewhere in the paragraph, as {@link FormattingMarkInCode} describes.
 */
record AsteriskInCode() implements BuiltInCheck {

    private static final FormattingMarkInCode ASTERISK = new FormattingMarkInCode('*');

    @Override
    public RuleId id() {
        return MarkupReading.rule("AsteriskInCode");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(MarkupCodeMessage.ODD_ASTERISKS, parsed.document().language());
        return ASTERISK.odd(parsed)
            .stream()
            .map(span -> new Finding(span.line().at(span.column()), message, Optional.empty()))
            .toList();
    }
}
