package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Warns about a quote absent from the text recognized in a picture or in rendered pages.
 *
 * <p>Recognizing the text in a picture drops and confuses characters that a reader of the picture
 * sees perfectly well, and the rendered pages of a document without a text layer are pictures, so a
 * quote missing from what was recognized is a reading worth checking rather than proof that the
 * source lacks the wording. The author is told to look at the source, and the run is not stopped.
 *
 * @param repository the project the archived sources are kept in
 */
record QuoteOcr(ProjectRepository repository) implements BuiltInCheck {

    private static final String MESSAGE
        = "The quote is not in the text recognized in \"%s\", and recognition is lossy, so it has "
            + "to be verified by eye";

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteOcr");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new QuoteEvidence(new SourceReading(document, this.repository()))
            .checks()
            .stream()
            .filter(check -> check.outcome() == QuoteOutcome.UNRECOGNIZED)
            .map(check -> check.found(MESSAGE))
            .toList();
    }
}
