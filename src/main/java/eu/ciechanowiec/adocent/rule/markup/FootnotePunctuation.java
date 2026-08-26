package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Rejects footnote text that ends without a period.
 *
 * <p>A footnote is read at the foot of the page, away from the sentence it hangs off, so it is read
 * as a statement of its own and closes like one. A footnote that reuses another footnote carries no
 * text of its own and is not held to this, and neither is a macro whose brackets never close, which
 * is a different defect with a rule of its own.
 */
record FootnotePunctuation() implements BuiltInCheck {

    private static final String PERIOD = ".";

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnotePunctuation");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new MarkupReading(document).prose()
            .stream()
            .map(FootnoteMacro::outsideCode)
            .flatMap(List::stream)
            .map(FootnotePunctuation::finding)
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(FootnoteMacro macro) {
        OptionalInt closed = macro.body().end();
        return closed.stream()
            .boxed()
            .map(end -> macro.line().text().substring(macro.end(), end))
            .filter(text -> !text.isEmpty() && !text.endsWith(PERIOD))
            .map(
                _ -> new Finding(
                    macro.line().at(macro.column()),
                    "Footnote text ends without a period, where a footnote is read as a statement of its own",
                    Optional.empty()
                )
            )
            .findFirst();
    }
}
