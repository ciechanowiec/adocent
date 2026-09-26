package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a bracket left unescaped inside a footnote body.
 *
 * <p>Asciidoctor ends a footnote at the first closing bracket that closes nothing else, so a bracket
 * pair written literally inside the text truncates the footnote there and spills the rest of it into
 * the page. The conversion succeeds and says nothing. The opening bracket of a macro always follows
 * its target rather than a space, so a space-preceded bracket inside a footnote is this defect and
 * nothing else, because the bracket attributes render it literally.
 */
record FootnoteBareBracket() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnoteBareBracket");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new MarkupReading(parsed).prose()
            .stream()
            .map(FootnoteMacro::in)
            .flatMap(List::stream)
            .map(FootnoteBareBracket::finding)
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(FootnoteMacro macro) {
        return macro.body()
            .bare()
            .stream()
            .boxed()
            .map(
                offset -> new Finding(
                    macro.line().at(offset + 1),
                    "Bracket left unescaped inside a footnote body, so Asciidoctor ends the footnote "
                        + "at the closing bracket that follows and spills the rest onto the page",
                    Optional.empty()
                )
            )
            .findFirst();
    }
}
