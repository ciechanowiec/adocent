package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.convention.ConventionChecks;
import eu.ciechanowiec.adocent.rule.diagram.DiagramChecks;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.rule.readability.ReadabilityChecks;
import eu.ciechanowiec.adocent.rule.structure.StructureChecks;
import eu.ciechanowiec.adocent.rule.terminology.TerminologyChecks;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every built-in check the JAR runs, made against one configuration.
 *
 * <p>The corpus reaches the checks through this one type rather than naming the groups wherever it
 * needs them, so a group that is written joins the corpus in one place. A check is made here the
 * same way the lint run makes it, which is what keeps a fixture a proof about the rule a user runs
 * rather than about a second assembly of it.
 *
 * @param configuration the effective configuration the checks read their settings from
 */
record BuiltInChecks(EffectiveConfiguration configuration) {

    private static final String EMPTY = "{}";

    /**
     * Makes every built-in check there is.
     *
     * @return the checks, group by group, in the order the groups were written
     */
    List<BuiltInCheck> all() {
        return Stream.of(
            new StructureChecks(this.configuration()).all(),
            new MarkupChecks().all(),
            new ProseChecks().all(),
            new TerminologyChecks().all(),
            new ConventionChecks().all(),
            new ReadabilityChecks(this.configuration()).all(),
            new DiagramChecks().all()
        ).flatMap(List::stream).toList();
    }

    /**
     * Gives the group of every rule a built-in check runs.
     *
     * <p>A group named here is a group the corpus owes fixtures for, which is what keeps a corpus
     * that lost the fixtures of a whole group from passing for a complete one. The group grows into
     * this set when its first check is written rather than when its first fixture is, so the two
     * cannot drift apart in either direction.
     *
     * @return the names of the groups, each named once
     */
    static Set<String> covered() {
        EffectiveConfiguration neutral = new EffectiveConfiguration(
            new YamlText(EMPTY).parsed(), new RuleCatalog(), Language.ENGLISH
        );
        return new BuiltInChecks(neutral).all().stream()
            .map(check -> check.id().group())
            .collect(Collectors.toUnmodifiableSet());
    }
}
