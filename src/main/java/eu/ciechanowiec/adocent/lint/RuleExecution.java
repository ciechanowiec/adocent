package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.CustomRule;
import eu.ciechanowiec.adocent.rule.LoadedRules;
import java.util.List;

/**
 * The rules a document is actually checked with, and what they raised.
 *
 * <p>A rule runs only when the configuration leaves it on for the document's language and the rule
 * itself declares that language. Both halves of that gate are asked here and nowhere else, so a rule
 * that is off and a rule that does not apply are skipped in exactly the same way and neither can
 * reach a document it was never meant to read.
 *
 * @param document      the parsed document to check
 * @param configuration the configuration values that apply to it
 * @param custom        the custom rules the project repository carries
 */
public record RuleExecution(
    Document document, EffectiveConfiguration configuration, LoadedRules custom
) {

    /**
     * Runs every rule the gate lets through.
     *
     * @return the findings the rules raised, in the order the rules raised them
     */
    public List<RaisedFinding> raised() {
        return this.custom().rules().stream()
            .filter(this::runs)
            .flatMap(rule -> this.raised(rule).stream())
            .toList();
    }

    private List<RaisedFinding> raised(CustomRule rule) {
        return rule.findings(this.document()).stream().map(finding -> named(rule, finding)).toList();
    }

    private boolean runs(CustomRule rule) {
        RuleDescriptor declared = rule.descriptor();
        return this.configuration().enabled(declared.id())
            && declared.appliesTo(this.document().language());
    }

    /*
     * The rule ID comes from the descriptor of the rule that was running rather than from the
     * finding, which is what stops a rule raising a finding in another rule's name.
     */
    private static RaisedFinding named(CustomRule rule, Finding raised) {
        return new RaisedFinding(rule.descriptor().id(), raised, Severity.ERROR);
    }
}
