package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.ConfiguredLanguage;
import eu.ciechanowiec.adocent.config.ConversionProfile;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.document.DocumentLanguage;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngines;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.markup.ProfileXrefTargets;
import eu.ciechanowiec.adocent.rule.source.Gathered;
import eu.ciechanowiec.adocent.vocabulary.ProjectVocabulary;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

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
 * Rule selection also needs only the language and configuration, so its metadata reading overlaps
 * the parse and reuses that same engine. Execution and reporting then share the completed selection.
 *
 * <p>Each conversion profile the configuration file declares is read for the cross-references its
 * conditionals break, and for nothing else: the profile changes which lines an output holds, not how
 * the lines read, so the whole rule set runs once over the document as written. The findings are
 * raised under the rule rejecting a cross-reference to an undeclared anchor and pass through the same
 * suppression as every other finding, and a run that selects no such rule reads no profile.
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
        LanguageToolEngines.warmingAhead(language);
        Gathered<RuleSelection> selecting = Gathered.started(
            () -> RuleSelection.of(this.effective(language)), "The rules could not be selected"
        );
        ParsedDocument parsed = this.parsed();
        RuleSelection selection = selecting.joined();
        LintResult result = new RuleExecution(
            parsed,
            selection,
            this.rules(),
            vocabulary
        ).result();
        List<RaisedFinding> raised = Stream.concat(
            result.findings().stream(), this.profiled(parsed, selection).stream()
        ).toList();
        return new LintResult(this.surviving(parsed, raised), result.context());
    }

    private List<RaisedFinding> profiled(ParsedDocument parsed, RuleSelection selection) {
        RuleId rule = ProfileXrefTargets.id();
        return selection.configuration().catalog().rule(rule)
            .filter(declared -> selection.contains(declared.id()))
            .map(declared -> this.profiled(parsed, declared))
            .orElseGet(List::of);
    }

    private List<RaisedFinding> profiled(ParsedDocument parsed, BuiltInRule declared) {
        return new ConfiguredConversion(this.rules().configuration()).profiles().stream()
            .flatMap(profile -> profiled(parsed, profile).stream())
            .map(finding -> new RaisedFinding(declared.id(), finding, declared.severity()))
            .toList();
    }

    private static List<Finding> profiled(ParsedDocument parsed, ConversionProfile profile) {
        return new ProfileXrefTargets(profile.name(), profile.attributes()).findings(parsed);
    }

    private List<RaisedFinding> surviving(ParsedDocument parsed, List<RaisedFinding> raised) {
        return new Suppressions(parsed.document().source(), new RuleNames(this.rules().registry()))
            .surviving(raised).stream().distinct().sorted().toList();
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

    private EffectiveConfiguration effective(Language language) {
        return new EffectiveConfiguration(
            this.rules().configuration(), this.rules().registry().catalog(), language
        );
    }
}
