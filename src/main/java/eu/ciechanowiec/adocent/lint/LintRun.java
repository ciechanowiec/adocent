package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.config.ConfiguredLanguage;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.vocabulary.ProjectVocabulary;
import java.util.List;

/**
 * One lint run over one document.
 *
 * <p>The order the steps take is the whole of what this type is: the rules are loaded before the
 * configuration is read, the document is parsed before its language is known, the language decides
 * which rules run, and the directives are applied only once every rule has had its say. Each step
 * needs what the one before it produced, and stating that once here keeps the order out of the
 * command that asks for it.
 *
 * @param rules the rules and configuration of the project repository
 * @param input the document to check
 */
public record LintRun(ProjectRuleSet rules, SafePath input) {

    /**
     * Checks the document.
     *
     * @return the findings that survive suppression, in the order the output states them
     * @throws FailedRunException when a rule or a suppression directive stops the run
     */
    public List<RaisedFinding> findings() {
        Document document = this.parsed();
        List<RaisedFinding> raised = new RuleExecution(
            document,
            this.effective(document),
            this.rules().custom(),
            new ProjectVocabulary(this.rules().repository(), document.language()).assembled()
        ).raised();
        return new Suppressions(document.source(), new RuleNames(this.rules().registry()))
            .surviving(raised)
            .stream()
            .sorted()
            .toList();
    }

    private Document parsed() {
        return new DocumentParse(
            this.rules().repository(),
            this.input(),
            new ConfiguredLanguage(this.rules().configuration()).fallback()
        ).model();
    }

    private EffectiveConfiguration effective(Document document) {
        return new EffectiveConfiguration(
            this.rules().configuration(), this.rules().registry().catalog(), document.language()
        );
    }
}
