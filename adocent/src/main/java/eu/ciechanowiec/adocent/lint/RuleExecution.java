package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.document.engine.PrintedPages;
import eu.ciechanowiec.adocent.document.language.ParagraphLanguages;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.Gathered;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.vocabulary.ProjectVocabulary;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The rules a document is actually checked with, and what they raised.
 *
 * <p>A rule runs only when the configuration leaves it on for its checking language and the rule
 * itself declares that language. The shared selection supplies that gate, so a rule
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
 * <p>A finding that repeats the problem a finding of another rule reports on the same words is
 * dropped, as {@link CoveredFindings} describes, so that one problem draws one finding.
 *
 * <p>The gate of a built-in rule is asked beside the rule itself, because what a built-in rule
 * declares is an entry of the catalog rather than a descriptor the class carries.
 *
 * <p>The project repository is carried with the rules, because a rule that reads an archived source or
 * asks Git what it holds needs the root those paths are resolved against, and the document states its
 * own path relative to that same root.
 *
 * @param parsed     the parsed document to check, with its native facts
 * @param selection  the document-language rules selected before parsing
 * @param rules      the rules and repository of the project the document belongs to
 * @param vocabulary the terms the document declares as its own, which the spelling rule
 *                   accepts and the rules about the case of a word read a name from
 */
public record RuleExecution(
    ParsedDocument parsed,
    RuleSelection selection,
    ProjectRuleSet rules,
    Vocabulary vocabulary
) {

    private static final String UNCHECKED = "LanguageTool could not read the document";

    /**
     * Runs document checks once and text checks over each paragraph-language reading.
     *
     * @return unsuppressed findings and the complete checking context
     */
    public LintResult result() {
        BuiltInChecks checks = new BuiltInChecks(
            this.selection().configuration(), this.rules().repository(), this.vocabulary()
        );
        List<WordRun> readings = new ParagraphLanguages(this.parsed()).readings().stream().map(this::words).toList();
        BuiltInRun ahead = this.run(checks.document());
        BuiltInRun deferred = this.run(checks.deferred());
        checks.gathered(this.parsed(), deferred::runs);
        Gathered<List<RaisedFinding>> words = Gathered.started(
            () -> readings.parallelStream().flatMap(reading -> reading.raised().stream()).toList(), UNCHECKED
        );
        List<RaisedFinding> found = CoveredFindings.kept(
            Stream.of(ahead.raised(), words.joined(), deferred.raised()).flatMap(List::stream).toList()
        );
        Set<RuleId> identifiers = Stream.concat(
            this.selection().identifiers().stream(),
            readings.stream().flatMap(reading -> reading.selection().identifiers().stream())
        ).collect(Collectors.toUnmodifiableSet());
        return new LintResult(
            found, LintContext.of(
                this.parsed(), identifiers, readings.stream().map(WordRun::parsed).toList(), this.pages()
            )
        );
    }

    /*
     * The pages of the PDF a conversion writes, which leaves the section about the document out unless the
     * configuration keeps it.
     */
    private PrintedPages pages() {
        EffectiveConfiguration configuration = this.selection().configuration();
        Optional<String> about = Optional.of(new ConfiguredConversion(configuration.configuration()))
            .filter(conversion -> !conversion.includeAbout())
            .flatMap(_ -> configuration.fragment("about"))
            .flatMap(fragment -> fragment.lines().findFirst());
        return PrintedPages.of(this.parsed().document(), this.rules().repository(), about);
    }

    private BuiltInRun run(List<BuiltInCheck> checks) {
        return new BuiltInRun(this.parsed(), this.selection(), checks);
    }

    private WordRun words(ParsedDocument reading) {
        boolean primary = reading.document().language() == this.parsed().document().language();
        EffectiveConfiguration configuration = primary ? this.selection().configuration() : new EffectiveConfiguration(
            this.rules().configuration(), this.rules().registry().catalog(), reading.document().language()
        );
        Vocabulary terms = primary ? this.vocabulary()
            : new ProjectVocabulary(this.rules().repository(), reading.document().language()).assembled();
        List<BuiltInCheck> checks = new BuiltInChecks(configuration, this.rules().repository(), terms).wording();
        Set<RuleId> builtIn = checks.stream().map(BuiltInCheck::id).collect(Collectors.toUnmodifiableSet());
        RuleSelection selected = primary ? this.selection() : RuleSelection.of(configuration);
        Set<RuleId> identities = selected.identifiers().stream()
            .filter(identifier -> "LanguageTool".equals(identifier.group()) || builtIn.contains(identifier))
            .collect(Collectors.toUnmodifiableSet());
        return new WordRun(reading, new RuleSelection(configuration, identities), terms, checks);
    }

    private record WordRun(
        ParsedDocument parsed, RuleSelection selection, Vocabulary vocabulary, List<BuiltInCheck> checks
    ) {

        private WordRun {
            checks = List.copyOf(checks);
        }

        /*
         * LanguageTool starts before the built-in wording checks rather than after them, because the
         * two read the same reading and neither waits for what the other raises. Started after them,
         * it would wait for the slowest of them while most of the threads stood idle.
         */
        private List<RaisedFinding> raised() {
            Gathered<List<RaisedFinding>> grammar = Gathered.started(this::grammar, UNCHECKED);
            List<RaisedFinding> builtIn = new BuiltInRun(this.parsed(), this.selection(), this.checks()).raised();
            return Stream.concat(builtIn.stream(), grammar.joined().stream()).toList();
        }

        private List<RaisedFinding> grammar() {
            return new LanguageToolCheck(this.parsed(), this.vocabulary()).raised().stream()
                .filter(raised -> this.selection().contains(raised.rule()))
                .map(WordRun::named).toList();
        }

        private static RaisedFinding named(LanguageToolFinding raised) {
            return new RaisedFinding(raised.rule(), raised.finding(), Severity.ERROR);
        }
    }
}
