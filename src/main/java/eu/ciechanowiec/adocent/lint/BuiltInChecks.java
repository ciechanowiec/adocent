package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.CitationChecks;
import eu.ciechanowiec.adocent.rule.convention.ConventionChecks;
import eu.ciechanowiec.adocent.rule.diagram.DiagramChecks;
import eu.ciechanowiec.adocent.rule.english.EnglishChecks;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.polish.PolishChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.rule.readability.ReadabilityChecks;
import eu.ciechanowiec.adocent.rule.source.SourceChecks;
import eu.ciechanowiec.adocent.rule.structure.StructureChecks;
import eu.ciechanowiec.adocent.rule.terminology.TerminologyChecks;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Every built-in check the JAR runs, made against one configuration.
 *
 * <p>The groups are named here and nowhere else. A run reaches the checks through this type, and so
 * does anything that has to know which checks there are, so a group that is written joins the
 * product in one place and cannot be run by one caller while another has never heard of it.
 *
 * <p>The checks that read a quote out of an archived source are handed out apart from the rest, so
 * that a run can ask for them last: searching for a quote means recognizing the pictures it was
 * taken from, and a run that has the pictures recognized while every other check reads the
 * document finishes sooner than one that waits for them first.
 *
 * @param configuration the effective configuration the checks read their settings from
 * @param repository    the project repository the checks reach the files of the project through
 * @param vocabulary    the vocabulary the document declares its own terms in
 * @param sources       the checks about the archived sources, with the evidence they share
 */
public record BuiltInChecks(
    EffectiveConfiguration configuration,
    ProjectRepository repository,
    Vocabulary vocabulary,
    SourceChecks sources
) {

    /**
     * Makes every built-in check against one configuration, with source evidence of its own.
     *
     * @param configuration the effective configuration the checks read their settings from
     * @param repository    the project repository the checks reach the files of the project through
     * @param vocabulary    the vocabulary the document declares its own terms in
     */
    public BuiltInChecks(EffectiveConfiguration configuration, ProjectRepository repository, Vocabulary vocabulary) {
        this(configuration, repository, vocabulary, new SourceChecks(repository));
    }

    /**
     * Makes every built-in check there is.
     *
     * @return the checks, group by group
     */
    public List<BuiltInCheck> all() {
        return Stream.concat(this.ahead().stream(), this.deferred().stream()).toList();
    }

    /**
     * Makes every built-in check but the ones about a quote.
     *
     * @return the checks, group by group
     */
    public List<BuiltInCheck> ahead() {
        return Stream.concat(this.document().stream(), this.wording().stream())
            .toList();
    }

    /**
     * Makes the built-in checks about a quote, which a run asks for last.
     *
     * @return those checks
     */
    public List<BuiltInCheck> deferred() {
        return this.sources().deferred();
    }

    /**
     * Starts gathering, ahead of the checks, the evidence the checks that run will read.
     *
     * @param parsed the document the checks are about to read, with its native facts
     * @param runs   which checks the run lets through
     */
    public void gathered(ParsedDocument parsed, Predicate<? super BuiltInCheck> runs) {
        this.sources().gathered(parsed, runs);
    }

    /*
     * The groups are named in two methods rather than in one because eleven of them in one method is
     * more of the product than a single method may reach for. The division is the question each
     * group asks: how the document is built, or how it is worded. Nothing reads the order they are
     * made in, because a run sorts its findings by where in the sources they were raised.
     */
    /**
     * Makes the checks whose document-wide structure and configuration aren't language-routed.
     *
     * @return the structural, markup, diagram, citation and source checks
     */
    public List<BuiltInCheck> document() {
        return Stream.of(
            new StructureChecks(this.configuration(), this.vocabulary()).all(),
            new MarkupChecks(this.vocabulary()).all(),
            new DiagramChecks(this.repository()).all(),
            CitationChecks.all(),
            this.sources().ahead()
        ).flatMap(List::stream).toList();
    }

    /**
     * Makes the text checks applied under the language of each paragraph reading.
     *
     * @return the prose, terminology, convention, readability and language checks
     */
    public List<BuiltInCheck> wording() {
        return Stream.of(
            new ProseChecks(this.vocabulary()).all(),
            new TerminologyChecks(
                this.repository(), this.configuration().flag(
                    RuleId.of("Terminology", "Acronyms")
                ).orElseThrow()
            ).all(),
            new ConventionChecks(this.vocabulary()).all(),
            new ReadabilityChecks(this.configuration()).all(),
            new EnglishChecks(this.vocabulary()).all(),
            new PolishChecks(
                this.vocabulary(), this.configuration().flag(
                    RuleId.of("Polish", "ActAbbreviation")
                ).orElseThrow()
            ).all()
        ).flatMap(List::stream).toList();
    }
}
