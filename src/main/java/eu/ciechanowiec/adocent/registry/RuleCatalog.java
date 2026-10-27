package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.CarriedJson;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * The complete catalog of built-in rules the JAR carries.
 *
 * <p>The manual includes this catalog directly from the same resource the runtime reads, so
 * the set of built-in rules is the same in every project repository and cannot be extended from one.
 * Conformance checks bind its identifiers and settings to the configuration schema.
 */
public final class RuleCatalog {

    private static final JsonNode CATALOG = new CarriedJson("built-in-rules").parsed();

    private final List<BuiltInRule> rules;

    private final Map<RuleId, BuiltInRule> byIdentifier;

    /**
     * Reads the catalog the JAR carries.
     */
    public RuleCatalog() {
        this(CATALOG);
    }

    RuleCatalog(JsonNode entries) {
        this.rules = entries.valueStream().map(RuleCatalog::declared).toList();
        this.byIdentifier = this.rules.stream()
            .collect(Collectors.toMap(BuiltInRule::id, Function.identity()));
    }

    private static BuiltInRule declared(JsonNode entry) {
        String identifier = entry.get("group").asString() + "." + entry.get("name").asString();
        String written = entry.get("id").asString();
        if (!identifier.equals(written)) {
            throw new FailedRunException(
                "The built-in rule identifier disagrees with its group and name: " + identifier
            );
        }
        return new BuiltInRule(
            new RuleId(entry.get("group").asString(), entry.get("name").asString()),
            entry.get("languages").asString(),
            "warning".equals(entry.get("severity").asString()) ? Severity.WARNING : Severity.ERROR,
            entry.get("summary").asString(),
            Optional.ofNullable(entry.get("setting")).map(RuleCatalog::setting),
            guidance(entry)
        );
    }

    private static RuleGuidance guidance(JsonNode entry) {
        JsonNode rationale = entry.get("rationale");
        JsonNode reference = entry.get("reference");
        JsonNode example = entry.get("failingExample");
        return new RuleGuidance(rationale.asString(), reference.asString(), example.asString());
    }

    /*
     * Each navigation off the parameter is named rather than chained. A JsonNode read only as the
     * qualifier of a further call reads as weakenable to TreeNode, which declares get but neither
     * asString nor asInt, so the weakened signature does not compile. Naming the hops gives the calls
     * a declared expected type, which is what lets TypeMayBeWeakened rule the weakening out itself.
     */
    private static RuleSetting setting(JsonNode declared) {
        JsonNode name = declared.get("name");
        JsonNode en = declared.get("en");
        JsonNode pl = declared.get("pl");
        JsonNode type = declared.get("type");
        return new RuleSetting(
            name.asString(), SettingValue.read(type.asString(), en), SettingValue.read(type.asString(), pl)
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
