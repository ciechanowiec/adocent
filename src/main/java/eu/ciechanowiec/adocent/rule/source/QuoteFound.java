package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a quote that is not in the text of the source it was taken from.
 *
 * <p>The quote is what binds a claim to its source, and it is checked against the archived copy the
 * reader opens rather than against the source as it stands today. A quote the archived copy does not
 * carry is therefore not a source that moved: it is support that was never there or that the entry
 * has since been pointed away from, and either way the claim now rests on nothing the reader can
 * find.
 *
 * @param repository the project the archived sources are kept in
 */
record QuoteFound(ProjectRepository repository) implements BuiltInCheck {

    private static final String MESSAGE
        = "The quote is not in the text extracted from \"%s\", so what the claim rests on is not there";

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteFound");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new QuoteEvidence(new SourceReading(document, this.repository()))
            .checks()
            .stream()
            .filter(check -> check.outcome() == QuoteOutcome.MISSING)
            .map(check -> check.found(MESSAGE))
            .toList();
    }
}
