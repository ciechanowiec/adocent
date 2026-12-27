package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.mark.OpenSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a footnote macro written directly after a span held by one mark.
 *
 * <p>The macro opens with a letter, so Asciidoctor doesn't close the span before it and renders the marks as
 * the characters they are. The footnote itself still expands, so nothing downstream shows that anything
 * went wrong: the sentence simply grows two stray marks.
 *
 * <p>A span held by two marks closes wherever its delimiter stands, so it is passed over. Either that span
 * or a space before the macro repairs the line, and the doubled mark is the repair that leaves no gap in
 * the sentence for a justified line to stretch.
 */
record FootnoteBoundary() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnoteBoundary");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return OpenSpan.in(parsed).stream()
            .filter(span -> FootnoteMacro.opens(span.tail()))
            .map(
                span -> new Finding(
                    span.following(), WordingCatalog.carried().formatted(
                        MarkupCodeMessage.JOINED_FOOTNOTE, parsed.document().language(), span.mark()
                    ), Optional.empty()
                )
            ).toList();
    }
}
