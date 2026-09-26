package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.source.Gathered;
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
 * <p>The two origins are gated alike but reached differently. A built-in rule is asked one rule at a
 * time, while LanguageTool reads the document once and says which of its rules objected, so the gate
 * is applied to what it raised rather than to what it was about to run. What an author sees is the
 * same either way: a rule that is off raises nothing.
 *
 * <p>The built-in rules about a quote are asked last, after every other rule, and what they read is
 * gathered from the moment the run starts: searching for a quote means recognizing the pictures it
 * was taken from, which is the slowest thing a run does, and the pictures are recognized on other
 * threads while every other rule reads the document. LanguageTool reads the document from that same
 * moment and on those same threads, because its reading is the longest a run makes of the wording
 * and it reads nothing a built-in rule writes. The order the rules are asked in reaches nothing
 * that is reported, because the run sorts its findings by where they were raised.
 *
 * <p>The gate of a built-in rule is asked beside the rule itself, because what a built-in rule
 * declares is an entry of the catalog rather than a descriptor the class carries.
 *
 * <p>The project repository is carried with the rules, because a rule that reads an archived source or
 * asks Git what it holds needs the root those paths are resolved against, and the document states its
 * own path relative to that same root.
 *
 * @param parsed        the parsed document to check, with its native facts
 * @param configuration the configuration values that apply to it
 * @param rules         the rules and repository of the project the document belongs to
 * @param vocabulary    the terms the document declares as its own, which the spelling rule
 *                      accepts and the rules about the case of a word read a name from
 */
public record RuleExecution(
    ParsedDocument parsed,
    EffectiveConfiguration configuration,
    ProjectRuleSet rules,
    Vocabulary vocabulary
) {

    private static final String UNCHECKED = "LanguageTool could not read the document";

    /**
     * Runs every rule the gate lets through.
     *
     * @return the findings the rules raised, in the order the rules raised them
     */
    public List<RaisedFinding> raised() {
        BuiltInChecks checks = new BuiltInChecks(this.configuration(), this.rules().repository(), this.vocabulary());
        BuiltInRun ahead = this.run(checks.ahead());
        BuiltInRun deferred = this.run(checks.deferred());
        checks.gathered(this.parsed(), deferred::runs);
        Gathered<List<RaisedFinding>> languageTool = Gathered.started(this::byLanguageTool, UNCHECKED);
        return Stream.of(ahead.raised(), languageTool.joined(), deferred.raised())
            .flatMap(List::stream)
            .toList();
    }

    private BuiltInRun run(List<BuiltInCheck> checks) {
        return new BuiltInRun(this.parsed(), this.configuration(), checks);
    }

    private List<RaisedFinding> byLanguageTool() {
        return new LanguageToolCheck(this.parsed(), this.vocabulary()).raised().stream()
            .filter(raised -> this.configuration().enabled(raised.rule()))
            .map(RuleExecution::named)
            .toList();
    }

    private static RaisedFinding named(LanguageToolFinding raised) {
        return new RaisedFinding(raised.rule(), raised.finding(), Severity.ERROR);
    }
}
