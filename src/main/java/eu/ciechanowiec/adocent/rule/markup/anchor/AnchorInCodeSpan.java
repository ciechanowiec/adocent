package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupAnchorMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.code.CodeSpan;
import eu.ciechanowiec.adocent.rule.markup.footnote.FootnoteMacro;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects an anchor or a footnote macro written inside a monospaced span.
 *
 * <p>A monospaced span is written to show a literal, but Asciidoctor still runs its inline
 * substitutions over the content. An anchor written there registers as a live anchor and renders as
 * nothing, and a footnote macro written there registers as a live footnote. Either way the literal
 * the author meant to show never appears, and the renderer says nothing. The passthrough form of a
 * span shows its content as written, which is what such a literal is written with.
 */
record AnchorInCodeSpan() implements BuiltInCheck {

    private static final String ANCHOR = "[[";

    @Override
    public RuleId id() {
        return MarkupReading.rule("AnchorInCodeSpan");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(CodeSpan::interpreted)
            .map(span -> finding(span, parsed.document().language()))
            .flatMap(Optional::stream)
            .toList();
    }

    /*
     * A span holding both an anchor and a footnote macro is one span written the wrong way, and one
     * defect at one source location is reported once.
     */
    private static Optional<Finding> finding(CodeSpan span, Language language) {
        String inner = span.inner();
        WordingCatalog catalog = WordingCatalog.carried();
        return raised(span, inner.contains(ANCHOR), catalog.text(MarkupAnchorMessage.ANCHOR_IN_CODE, language))
            .or(
                () -> raised(
                    span, FootnoteMacro.holds(inner), catalog.text(MarkupAnchorMessage.FOOTNOTE_IN_CODE, language)
                )
            );
    }

    private static Optional<Finding> raised(CodeSpan span, boolean written, String message) {
        return Optional.of(span)
            .filter(_ -> written)
            .map(held -> new Finding(held.line().at(held.column()), message, Optional.empty()));
    }
}
