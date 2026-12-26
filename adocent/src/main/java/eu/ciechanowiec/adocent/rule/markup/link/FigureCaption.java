package eu.ciechanowiec.adocent.rule.markup.link;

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
 * Requires caption presence only where native syntax positively establishes figure use.
 */
record FigureCaption() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("FigureCaption");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(MarkupTextMessage.NO_CAPTION, parsed.document().language());
        return parsed.facts().structure().references().visuals().stream()
            .filter(
                visual -> visual.origin().figure() && visual.caption().assessed() && visual.caption().text().isEmpty()
            ).map(visual -> new Finding(visual.origin().span(), message, Optional.empty())).toList();
    }
}
