package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
        return UNDERSCORE.odd(parsed)
            .stream()
            .map(UnderscoreInCode::finding)
            .toList();
    }

    private static Finding finding(CodeSpan span) {
        return new Finding(
            span.line().at(span.column()),
            "Odd number of underscores inside a monospaced span, where Asciidoctor reads the odd one as "
                + "an italic delimiter and pairs it with an underscore elsewhere in the paragraph; write "
                + "the span as `+...+` to keep it literal",
            Optional.empty()
        );
    }
}
