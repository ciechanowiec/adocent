package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DurationNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Requires explicit units in recognizable elapsed-time expressions.
 *
 * @param vocabulary the names whose exact notation is preserved
 */
record Duration(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Duration");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new DateWording(document).findings(
            this.vocabulary(), DurationNotation::defects,
            "'%s' gives a duration without ISO 8601 notation or explicit time units"
        );
    }
}
