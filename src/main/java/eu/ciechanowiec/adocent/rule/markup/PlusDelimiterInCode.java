package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(span -> RUN.matcher(span.inner()).matches())
            .map(PlusDelimiterInCode::finding)
            .toList();
    }

    private static Finding finding(CodeSpan span) {
        return new Finding(
            span.line().at(span.column()),
            "Run of plus signs written as the content of a monospaced span, which Asciidoctor reads "
                + "as a passthrough delimiter and consumes instead of showing",
            Optional.empty()
        );
    }
}
