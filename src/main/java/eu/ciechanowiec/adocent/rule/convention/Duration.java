package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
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
    public List<Finding> findings(ParsedDocument parsed) {
        return new DateWording(parsed).findings(
            this.vocabulary(), DurationNotation::defects,
            "'%s' gives a duration without ISO 8601 notation or explicit time units"
        );
    }
}
