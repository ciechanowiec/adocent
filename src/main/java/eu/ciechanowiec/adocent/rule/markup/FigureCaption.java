package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Requires caption presence only where native syntax positively establishes figure use.
 */
record FigureCaption() implements BuiltInCheck {

    private static final String MESSAGE = "Figure has no caption; add a title to the visual "
        + "or its qualifying enclosing example";

    @Override
    public RuleId id() {
        return MarkupReading.rule("FigureCaption");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.markup().structure().stream().flatMap(structure -> structure.references().visuals().stream())
            .filter(
                visual -> visual.origin().figure() && visual.caption().assessed() && visual.caption().text().isEmpty()
            )
            .map(visual -> new Finding(visual.origin().span(), MESSAGE, Optional.empty())).toList();
    }
}
