package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;

/**
 * The numeric setting one rule checks against, as the run resolved it.
 *
 * <p>A rule that carries a limit never writes the limit down. The catalog declares which setting the
 * rule takes and what the built-in value of it is in each language, the project configuration may
 * assign another value, and the effective configuration settles the two. Reading the settled value
 * here is what keeps the figure a reader sees in the registry the figure the rule actually applies.
 *
 * @param configuration the effective configuration of the run
 * @param rule          the rule whose setting is read
 */
public record ConfiguredSetting(EffectiveConfiguration configuration, RuleId rule) {

    /**
     * Gives the value of the setting.
     *
     * @return the value the run resolved for this rule
     * @throws FailedRunException when the catalog declares no setting for the rule
     */
    public int value() {
        return this.configuration()
            .setting(this.rule())
            .orElseThrow(
                () -> new FailedRunException(
                    "The rule catalog declares no numeric setting for %s".formatted(this.rule())
                )
            );
    }
}
