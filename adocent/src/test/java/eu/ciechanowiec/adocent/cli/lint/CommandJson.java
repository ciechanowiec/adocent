package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.List;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Schema-checked command answers and language applicability shared by rule integration tests.
 */
@UtilityClass
public final class CommandJson {

    public static List<JsonNode> matching(JsonNode answer, String rule) {
        return answer.get("findings").valueStream().filter(finding -> finding.get("rule").asString().equals(rule))
            .toList();
    }

    public static JsonNode assertSchema(Outcome outcome, String schema) {
        assertFalse(outcome.silentOnStandardOutput(), outcome.toString());
        JsonNode answer = JsonMapper.shared().readTree(outcome.output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/" + schema + ".schema.json").text()).validate(answer)
        );
        return answer;
    }

    public static void assertPolishRule(CommandRun run, String identifier) {
        JsonNode rules = assertSchema(run.perform("rules", "--json"), "rules-output");
        JsonNode rule = rules.valueStream().filter(item -> identifier.equals(item.get("id").asString()))
            .findFirst().orElseThrow();
        assertTrue(rule.get("applicable").get("pl").asBoolean());
        assertFalse(rule.get("applicable").get("en").asBoolean());
    }
}
