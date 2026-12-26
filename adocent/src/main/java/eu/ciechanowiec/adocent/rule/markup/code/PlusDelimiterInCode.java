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
import java.util.regex.Pattern;

/**
 * Rejects a run of plus signs written as the content of a monospaced span.
 *
 * <p>Three or more plus signs open a passthrough block, and Asciidoctor recognizes the opening before
 * it reads the span holding it, so the run is consumed as a delimiter instead of being shown. The
 * span renders empty and the rest of the paragraph is dragged into a passthrough. Escaping each plus
 * sign, or writing the run inside a passthrough of its own, shows it as it was written.
 */
record PlusDelimiterInCode() implements BuiltInCheck {

    private static final Pattern RUN = Pattern.compile("\\+{3,}");

    @Override
    public RuleId id() {
        return MarkupReading.rule("PlusDelimiterInCode");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(MarkupCodeMessage.PLUS_RUN, parsed.document().language());
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(span -> RUN.matcher(span.inner()).matches())
            .map(span -> new Finding(span.line().at(span.column()), message, Optional.empty()))
            .toList();
    }
}
