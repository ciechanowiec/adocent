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
 * Rejects an odd number of italicizing underscores inside a monospaced span.
 *
 * <p>An underscore written there as a character of the content is read as an italic delimiter and
 * pairs with an underscore elsewhere in the paragraph, as {@link FormattingMarkInCode} describes. A
 * span naming the underscore itself, such as {@code `_`}, or a name that begins or ends with one is the
 * usual victim, while an underscore between two letters or digits, as in {@code snake_case}, is part of
 * the name.
 */
record UnderscoreInCode() implements BuiltInCheck {

    private static final FormattingMarkInCode UNDERSCORE = new FormattingMarkInCode('_');

    @Override
    public RuleId id() {
        return MarkupReading.rule("UnderscoreInCode");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(
            MarkupCodeMessage.ODD_UNDERSCORES, parsed.document().language()
        );
        return UNDERSCORE.odd(parsed)
            .stream()
            .map(span -> new Finding(span.line().at(span.column()), message, Optional.empty()))
            .toList();
    }
}
