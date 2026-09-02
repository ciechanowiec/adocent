package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Warns about a quote whose source no text can be read out of.
 *
 * <p>A page-described document whose rendered pages recognition reads nothing in, a container
 * adocent cannot open, a file whose bytes are not text: none of these is a source with a broken
 * quote, because no search ever ran. The author is told to open the source and read the quote out of it, and the run is
 * not
 * stopped, since nothing here says the claim is wrong.
 *
 * @param repository the project the archived sources are kept in
 */
record QuoteUnverifiable(ProjectRepository repository) implements BuiltInCheck {

    private static final String MESSAGE
        = "No text can be extracted from \"%s\", so the quote has to be verified by eye";

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteUnverifiable");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new QuoteEvidence(new SourceReading(document, this.repository()))
            .checks()
            .stream()
            .filter(check -> check.outcome() == QuoteOutcome.UNREADABLE)
            .map(check -> check.found(MESSAGE))
            .toList();
    }
}
