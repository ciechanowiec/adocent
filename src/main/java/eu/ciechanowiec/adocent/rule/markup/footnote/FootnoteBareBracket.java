package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a bracket left unescaped inside a footnote body.
 *
 * <p>Asciidoctor ends a footnote at the first closing bracket that closes nothing else, so a bracket
 * pair written literally inside the text truncates the footnote there and spills the rest of it into
 * the page. The conversion succeeds and says nothing. The opening bracket of a macro always follows
 * its target rather than a space, so a space-preceded bracket inside a footnote is this defect and
 * nothing else, because the bracket attributes render it literally. A bracket inside a passthrough
 * written with plus signs is content and ends nothing.
 */
record FootnoteBareBracket() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnoteBareBracket");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(
            MarkupTextMessage.FOOTNOTE_BRACKET, parsed.document().language()
        );
        return new MarkupReading(parsed).prose()
            .stream()
            .map(FootnoteMacro::in)
            .flatMap(List::stream)
            .map(macro -> finding(macro, message))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(FootnoteMacro macro, String message) {
        return macro.body()
            .bare()
            .stream()
            .boxed()
            .map(offset -> new Finding(macro.line().at(offset + 1), message, Optional.empty()))
            .findFirst();
    }
}
