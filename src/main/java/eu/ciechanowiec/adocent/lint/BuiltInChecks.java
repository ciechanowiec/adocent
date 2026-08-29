package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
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
import java.util.stream.Stream;

/**
 * Every built-in check the JAR runs, made against one configuration.
 *
 * <p>The groups are named here and nowhere else. A run reaches the checks through this type, and so
 * does anything that has to know which checks there are, so a group that is written joins the
 * product in one place and cannot be run by one caller while another has never heard of it.
 *
 * @param configuration the effective configuration the checks read their settings from
 * @param repository    the project repository the checks reach the files of the project through
 * @param vocabulary    the vocabulary the document declares its own terms in
 */
public record BuiltInChecks(
    EffectiveConfiguration configuration, ProjectRepository repository, Vocabulary vocabulary
) {

    /**
     * Makes every built-in check there is.
     *
     * @return the checks, group by group
     */
    public List<BuiltInCheck> all() {
        return Stream.concat(this.aboutTheDocument().stream(), this.aboutTheWords().stream())
            .toList();
    }

    /*
     * The groups are named in two methods rather than in one because eleven of them in one method is
     * more of the product than a single method may reach for. The division is the question each
     * group asks: how the document is built, or how it is worded. Nothing reads the order they are
     * made in, because a run sorts its findings by where in the sources they were raised.
     */
    private List<BuiltInCheck> aboutTheDocument() {
        return Stream.of(
            new StructureChecks(this.configuration()).all(),
            new MarkupChecks().all(),
            new DiagramChecks().all(),
            new CitationChecks().all(),
            new SourceChecks(this.repository()).all()
        ).flatMap(List::stream).toList();
    }

    private List<BuiltInCheck> aboutTheWords() {
        return Stream.of(
            new ProseChecks(this.vocabulary()).all(),
            new TerminologyChecks().all(),
            new ConventionChecks().all(),
            new ReadabilityChecks(this.configuration()).all(),
            new EnglishChecks(this.vocabulary()).all(),
            new PolishChecks(this.vocabulary()).all()
        ).flatMap(List::stream).toList();
    }
}
