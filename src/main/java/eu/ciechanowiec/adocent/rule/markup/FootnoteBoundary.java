package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a footnote macro written directly after a monospaced span.
 *
 * <p>Without a space after a monospaced span, Asciidoctor can fail to recognize the delimiter that
 * closes the span and renders both delimiters as the characters they are. The footnote itself still
 * expands, so nothing downstream shows that anything went wrong: the sentence simply grows two stray
 * backticks. A space before the macro is the whole repair.
 */
record FootnoteBoundary() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnoteBoundary");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(span -> FootnoteMacro.opens(span.tail()))
            .map(FootnoteBoundary::finding)
            .toList();
    }

    private static Finding finding(CodeSpan span) {
        return new Finding(
            span.line().at(span.following()),
            "Footnote macro written directly after a monospaced span, which makes Asciidoctor "
                + "render the delimiters of the span as literal characters",
            Optional.empty()
        );
    }
}
