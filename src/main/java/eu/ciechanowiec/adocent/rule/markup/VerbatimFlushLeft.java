package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rejects a verbatim block whose every line is indented.
 *
 * <p>A verbatim block is already inset by the stylesheet, so spaces baked into every line of the
 * content inset it a second time and the content sits visibly off-center inside its own frame. The
 * inset belongs to the theme, and the content starts at the first column. Indentation that only
 * some lines carry is the shape of the content and is left alone.
 */
record VerbatimFlushLeft() implements BuiltInCheck {

    private static final int FIRST = 1;

    @Override
    public RuleId id() {
        return MarkupReading.rule("VerbatimFlushLeft");
    }

    @Override
    public List<Finding> findings(Document document) {
        return VerbatimRun.in(new MarkupReading(document).lines())
            .stream()
            .flatMap(VerbatimFlushLeft::on)
            .toList();
    }

    private static Stream<Finding> on(VerbatimRun run) {
        return run.indent()
            .filter(indent -> indent >= FIRST)
            .stream()
            .map(
                indent -> new Finding(
                    run.content().getFirst().at(FIRST),
                    "Verbatim block content is indented %d column(s), where the inset belongs to the "
                        .formatted(indent) + "stylesheet and the shallowest line starts at column 1",
                    Optional.empty()
                )
            );
    }
}
