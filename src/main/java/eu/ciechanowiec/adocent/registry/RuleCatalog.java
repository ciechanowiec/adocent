package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.FailedRunException;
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
        String carried = new CarriedResource(RESOURCE).text();
        try {
            JsonNode entries = JsonMapper.builder().build().readTree(carried);
            return entries.valueStream().map(RuleCatalog::declared).toList();
        } catch (JacksonException _) {
            throw new FailedRunException("The adocent JAR carries no readable rule catalog");
        }
    }

    private static BuiltInRule declared(JsonNode entry) {
        return new BuiltInRule(
            new RuleId(entry.get("group").asString(), entry.get("name").asString()),
            entry.get("languages").asString(),
            "warning".equals(entry.get("severity").asString()) ? Severity.WARNING : Severity.ERROR,
            entry.get("summary").asString(),
            Optional.ofNullable(entry.get("setting")).map(RuleCatalog::setting),
            guidance(entry)
        );
    }

    /*
     * Every built-in rule states all three pieces, so they are read the way the summary is read and
     * not as pieces that may be missing. The guidance carries them as optional values all the same,
     * because a custom rule, which the project writes and the catalog does not, may omit any of them.
     */
    private static RuleGuidance guidance(JsonNode entry) {
        JsonNode rationale = entry.get("rationale");
        JsonNode reference = entry.get("reference");
        JsonNode example = entry.get("failingExample");
        return new RuleGuidance(
            Optional.of(rationale.asString()),
            Optional.of(reference.asString()),
            Optional.of(example.asString())
        );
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
        return new RuleSetting(name.asString(), en.asInt(), pl.asInt());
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
