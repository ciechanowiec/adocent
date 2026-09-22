package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.TimeNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Requires explicit zones beside recognizable times of day.
 *
 * @param vocabulary the names whose exact notation is preserved
 */
record TimeZone(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ConventionChecks.rule("TimeZone");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new DateWording(document).findings(
            this.vocabulary(), TimeNotation::defects,
            "'%s' gives a time of day without an explicit timezone offset or name"
        );
    }
}
