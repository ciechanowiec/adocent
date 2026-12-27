package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.footnote.FootnoteMacro;
import eu.ciechanowiec.adocent.rule.markup.mark.OpenSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a span held by one mark whose closing mark stands directly before a letter or digit.
 *
 * <p>An ending glued to a formatted word is the usual case, as in {@code _deposit_s} or the Polish
 * {@code [.lang-en]#pool#u}. Asciidoctor doesn't close the span there and renders its marks as
 * characters. A footnote macro after the span has a rule of its own.
 */
record MarkBoundary() implements BuiltInCheck {

    private static final String HASH = "#";

    @Override
    public RuleId id() {
        return MarkupReading.rule("MarkBoundary");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return OpenSpan.in(parsed).stream()
            .filter(span -> !FootnoteMacro.opens(span.tail()) && !numbered(span))
            .map(
                span -> new Finding(
                    span.following(), WordingCatalog.carried().formatted(
                        MarkupCodeMessage.JOINED_MARK, parsed.document().language(), span.mark()
                    ), Optional.empty()
                )
            ).toList();
    }

    /*
     * A hash before a digit names an issue or a pull request, as in #12 and PR#13, and holds no span.
     */
    private static boolean numbered(OpenSpan span) {
        return HASH.equals(span.mark()) && Character.isDigit(span.tail().charAt(0));
    }
}
