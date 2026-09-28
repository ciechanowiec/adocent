package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.ConfiguredLanguage;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.document.DocumentLanguage;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.PrintedPages;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngines;
import eu.ciechanowiec.adocent.registry.RegisteredRule;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.readability.ProseMeasure;
import eu.ciechanowiec.adocent.vocabulary.ProjectVocabulary;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.function.Predicate;

/**
 * One lint run over one document.
 *
 * <p>The order the steps take is the whole of what this type is: the rules are loaded before the
 * configuration is read, the language is read off the filename and the configuration, the vocabulary
 * is loaded, the document is parsed, and the language decides which rules run. The directives are
 * applied only once every rule has had its say. Each step needs what the one before it produced,
 * and stating that once here keeps the order out of the command that asks for it.
 *
 * <p>The language is read before the parse rather than off the parsed document, because the
 * grammar engines of a language take about as long to warm as the parse takes, and the parse holds
 * one thread while every other is idle. Warming them from the moment the language is known puts the
 * two side by side, and the rules that read with the engines find them warm.
 *
 * @param rules the rules and configuration of the project repository
 * @param input the document to check
 */
public record LintRun(ProjectRuleSet rules, SafePath input) {

    /**
     * Checks the document.
     *
     * <p>A file included from two places is expanded at both of them, because that is what the
     * document holds, and a rule reading it twice raises the same complaint about the same line
     * twice. The two are one finding, so the identical ones are folded together before the list is
     * ordered rather than being reported as though the author had written the fault twice.
     *
     * @return the findings that survive suppression, in the order the output states them, and what
     *         the run read and ran to find them
     * @throws FailedRunException when the vocabulary, a rule or a suppression directive stops the run
     */
    public LintResult result() {
        Language language = this.language();
        Vocabulary vocabulary = new ProjectVocabulary(this.rules().repository(), language).assembled();
        new LanguageToolEngines().warmingAhead(language);
        ParsedDocument parsed = this.parsed();
        Document document = parsed.document();
        EffectiveConfiguration effective = this.effective(document);
        List<RaisedFinding> raised = new RuleExecution(
            parsed,
            effective,
            this.rules(),
            vocabulary
        ).raised();
        List<RaisedFinding> surviving = new Suppressions(
            document.source(), new RuleNames(this.rules().registry())
        ).surviving(raised).stream().distinct().sorted().toList();
        return new LintResult(surviving, this.context(parsed, effective));
    }

    /*
     * A rule counts as run under the same two conditions the registry report reads: it applies to the
     * language of the document, and the effective configuration has it on.
     */
    private LintContext context(ParsedDocument parsed, EffectiveConfiguration effective) {
        Language language = parsed.document().language();
        Predicate<RegisteredRule> runs = rule -> rule.appliesTo(language) && effective.enabled(rule.id());
        return new LintContext(
            parsed.document().input().toString(),
            language,
            (int) this.rules().registry().rules().stream().filter(runs).count(),
            ProseMeasure.of(parsed),
            PrintedPages.of(parsed.document().source())
        );
    }

    private Language language() {
        return new DocumentLanguage(this.input().value(), this.fallback()).chosen();
    }

    private ParsedDocument parsed() {
        return new DocumentParse(this.rules().repository(), this.input(), this.fallback()).parsed();
    }

    private Language fallback() {
        return new ConfiguredLanguage(this.rules().configuration()).fallback();
    }

    private EffectiveConfiguration effective(Document document) {
        return new EffectiveConfiguration(
            this.rules().configuration(), this.rules().registry().catalog(), document.language()
        );
    }
}
