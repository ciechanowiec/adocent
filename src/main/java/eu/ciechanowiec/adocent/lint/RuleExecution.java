package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.rule.CustomRule;
import eu.ciechanowiec.adocent.rule.LoadedRules;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

/**
 * The rules a document is actually checked with, and what they raised.
 *
 * <p>A rule runs only when the configuration leaves it on for the document's language and the rule
 * itself declares that language. Both halves of that gate are asked here and nowhere else, so a rule
 * that is off and a rule that does not apply are skipped in exactly the same way and neither can
 * reach a document it was never meant to read.
 *
 * <p>The two origins are gated alike but reached differently. A custom rule is asked one rule at a
 * time, while LanguageTool reads the document once and says which of its rules objected, so the gate
 * is applied to what it raised rather than to what it was about to run. What an author sees is the
 * same either way: a rule that is off raises nothing.
 *
 * @param document      the parsed document to check
 * @param configuration the configuration values that apply to it
 * @param custom        the custom rules the project repository carries
 * @param vocabulary    the spellings the document accepts beyond LanguageTool's own
 */
public record RuleExecution(
    Document document,
    EffectiveConfiguration configuration,
    LoadedRules custom,
    Vocabulary vocabulary
) {

    /**
     * Runs every rule the gate lets through.
     *
     * @return the findings the rules raised, in the order the rules raised them
     */
    public List<RaisedFinding> raised() {
        return Stream.concat(this.byCustomRules().stream(), this.byLanguageTool().stream()).toList();
    }

    private List<RaisedFinding> raised(CustomRule rule) {
        return rule.findings(this.document()).stream().map(finding -> named(rule, finding)).toList();
    }

    private List<RaisedFinding> byCustomRules() {
        return this.custom().rules().stream()
            .filter(this::runs)
            .flatMap(rule -> this.raised(rule).stream())
            .toList();
    }

    private List<RaisedFinding> byLanguageTool() {
        return new LanguageToolCheck(this.document(), this.vocabulary()).raised().stream()
            .filter(raised -> this.configuration().enabled(raised.rule()))
            .map(RuleExecution::named)
            .toList();
    }

    private boolean runs(CustomRule rule) {
        RuleDescriptor declared = rule.descriptor();
        return this.configuration().enabled(declared.id())
            && declared.appliesTo(this.document().language());
    }

    private static RaisedFinding named(LanguageToolFinding raised) {
        return new RaisedFinding(raised.rule(), raised.finding(), Severity.ERROR);
    }

    /*
     * The rule ID comes from the descriptor of the rule that was running rather than from the
     * finding, which is what stops a rule raising a finding in another rule's name.
     */
    private static RaisedFinding named(CustomRule rule, Finding raised) {
        return new RaisedFinding(rule.descriptor().id(), raised, Severity.ERROR);
    }
}
