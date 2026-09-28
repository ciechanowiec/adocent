package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.LanguageToolRegistry;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import tools.jackson.core.JsonGenerator;

/**
 * The complete effective registry written as one JSON array.
 *
 * <p>The array holds the built-in rules of the JAR beside the rules of the pinned LanguageTool
 * version, ordered by rule ID and therefore interleaved rather than grouped by origin. That is what
 * makes the output answer the question it is asked: which rules this repository runs, not which
 * rules came from where.
 *
 * @param rules the rules and configuration of the project repository
 */
public record RegistryJson(ProjectRuleSet rules) {

    /**
     * Writes the effective registry.
     *
     * @return the JSON array of every rule, ordered by rule ID
     */
    public String text() {
        return new JsonText(this::written).value();
    }

    private void written(JsonGenerator generator) {
        RuleSelection english = RuleSelection.of(this.resolved(Language.ENGLISH));
        RuleSelection polish = RuleSelection.of(this.resolved(Language.POLISH));
        generator.writeStartArray();
        this.shapes().stream()
            .filter(shape -> english.contains(shape.registered().id()) || polish.contains(shape.registered().id()))
            .forEach(shape -> new RuleJson(shape, english, polish).written(generator));
        generator.writeEndArray();
    }

    private List<RuleShape> shapes() {
        return Stream.of(
            this.rules().registry().catalog().rules().stream().map(RuleShape::of),
            new LanguageToolRegistry().entries().stream().map(RuleShape::of)
        )
            .flatMap(shapes -> shapes)
            .sorted(Comparator.comparing(shape -> shape.registered().id()))
            .toList();
    }

    private EffectiveConfiguration resolved(Language language) {
        return new EffectiveConfiguration(
            this.rules().configuration(), this.rules().registry().catalog(), language
        );
    }
}
