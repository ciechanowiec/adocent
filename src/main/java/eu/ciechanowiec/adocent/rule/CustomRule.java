package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.List;

/**
 * One custom rule of a project repository, compiled and ready to run.
 *
 * <p>The descriptor is read once, while the rule is being loaded, so every later reading of what the
 * rule declares gives the same answer and a rule that fails to describe itself stops the run before
 * any document is parsed. The source path is kept beside the rule because it is the name a
 * diagnostic uses: an author looking for a rule that failed looks for the file that declares it.
 *
 * @param descriptor what the rule declared about itself when it was loaded
 * @param rule       the loaded rule
 * @param source     the rule file, relative to the project repository root
 */
public record CustomRule(RuleDescriptor descriptor, Rule rule, Path source) {

    /**
     * Runs the rule over one document.
     *
     * @param document the parsed document to check
     * @return the findings the rule raised, in the order it raised them
     * @throws FailedRunException when the rule throws
     */
    public List<Finding> findings(Document document) {
        return new ForeignCall(this.rule(), this.source()).findings(document);
    }
}
