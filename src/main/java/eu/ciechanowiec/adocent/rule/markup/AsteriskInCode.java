package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
        return ASTERISK.odd(parsed)
            .stream()
            .map(AsteriskInCode::finding)
            .toList();
    }

    private static Finding finding(CodeSpan span) {
        return new Finding(
            span.line().at(span.column()),
            "Odd number of asterisks inside a monospaced span, where Asciidoctor reads the odd one "
                + "as a bold delimiter and pairs it with an asterisk elsewhere in the paragraph",
            Optional.empty()
        );
    }
}
