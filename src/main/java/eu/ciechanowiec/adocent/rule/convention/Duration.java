package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionDateMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DurationNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
            WordingCatalog.carried().text(ConventionDateMessage.DURATION, parsed.document().language())
        );
    }
}
