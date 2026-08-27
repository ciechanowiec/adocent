package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.CitationChecks;
import eu.ciechanowiec.adocent.rule.convention.ConventionChecks;
import eu.ciechanowiec.adocent.rule.diagram.DiagramChecks;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.rule.readability.ReadabilityChecks;
import eu.ciechanowiec.adocent.rule.source.SourceChecks;
import eu.ciechanowiec.adocent.rule.structure.StructureChecks;
import eu.ciechanowiec.adocent.rule.terminology.TerminologyChecks;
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
 */
public record BuiltInChecks(EffectiveConfiguration configuration, ProjectRepository repository) {

    /**
     * Makes every built-in check there is.
     *
     * @return the checks, group by group, in the order the groups were written
     */
    public List<BuiltInCheck> all() {
        return Stream.of(
            new StructureChecks(this.configuration()).all(),
            new MarkupChecks().all(),
            new ProseChecks().all(),
            new TerminologyChecks().all(),
            new ConventionChecks().all(),
            new ReadabilityChecks(this.configuration()).all(),
            new DiagramChecks().all(),
            new CitationChecks().all(),
            new SourceChecks(this.repository()).all()
        ).flatMap(List::stream).toList();
    }
}
