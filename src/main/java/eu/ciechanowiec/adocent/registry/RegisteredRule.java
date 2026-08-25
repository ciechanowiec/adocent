package eu.ciechanowiec.adocent.registry;

/**
 * One rule of the effective registry, named together with where it came from.
 *
 * @param id     the rule ID
 * @param origin where the rule came from
 */
public record RegisteredRule(RuleId id, RuleOrigin origin) {
}
