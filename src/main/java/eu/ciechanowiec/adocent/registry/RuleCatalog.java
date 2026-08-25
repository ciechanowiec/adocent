package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.airness.Justification;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The complete catalog of built-in rules the JAR carries.
 *
 * <p>The catalog is derived from the rule tables of the specification and travels as a resource, so
 * the set of built-in rules is the same in every project repository and cannot be extended from one.
 * A conformance test holds the resource to those tables.
 */
public final class RuleCatalog {

    private static final String RESOURCE = "/registry/built-in-rules.json";

    private final List<BuiltInRule> rules;

    private final Map<RuleId, BuiltInRule> byIdentifier;

    /**
     * Reads the catalog the JAR carries.
     */
    public RuleCatalog() {
        this.rules = read();
        this.byIdentifier = this.rules.stream()
            .collect(Collectors.toMap(BuiltInRule::id, Function.identity()));
    }

    private static List<BuiltInRule> read() {
        try (InputStream source = RuleCatalog.class.getResourceAsStream(RESOURCE)) {
            JsonNode entries = JsonMapper.builder().build().readTree(source);
            return entries.valueStream().map(RuleCatalog::declared).toList();
        } catch (IOException | JacksonException _) {
            throw new FailedRunException("The adocent JAR carries no readable rule catalog");
        }
    }

    private static BuiltInRule declared(JsonNode entry) {
        return new BuiltInRule(
            new RuleId(entry.get("group").asString(), entry.get("name").asString()),
            entry.get("languages").asString(),
            "warning".equals(entry.get("severity").asString()) ? Severity.WARNING : Severity.ERROR,
            entry.get("summary").asString(),
            Optional.ofNullable(entry.get("setting")).map(RuleCatalog::setting)
        );
    }

    @SuppressWarnings("TypeMayBeWeakened")
    @Justification(
        "TreeNode, the weaker type proposed, declares neither asString nor asInt, so the body "
            + "reads no value through it and the weakened signature does not compile"
    )
    private static RuleSetting setting(JsonNode declared) {
        return new RuleSetting(
            declared.get("name").asString(), declared.get("en").asInt(), declared.get("pl").asInt()
        );
    }

    /**
     * Gives every built-in rule, ordered as the specification lists them.
     *
     * @return the built-in rules
     */
    public List<BuiltInRule> rules() {
        return List.copyOf(this.rules);
    }

    /**
     * Finds one built-in rule by its rule ID.
     *
     * @param identifier the rule ID to look for
     * @return the rule carrying that ID, or an empty result when no built-in rule does
     */
    public Optional<BuiltInRule> rule(RuleId identifier) {
        return Optional.ofNullable(this.byIdentifier.get(identifier));
    }
}
