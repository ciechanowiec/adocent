package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PromulgationCommandTest {

    @ParameterizedTest
    @CsvSource({"pl,on,1", "pl,off,0", "en,on,0", "en,off,0"})
    void selectsJournalStyleWithoutAffectingSentenceSpacing(
        String language, String enabled, int expected,
        @TempDir Path root
    ) {
        CommandRun run = ProseProject.prepared(root);
        run.configured("rules:\n  Polish.PromulgationReference: " + enabled + "\n" + CommandRun.FRAGMENT_RULES);
        String file = "journal." + language + ".adoc";
        run.document(file, "= Journal\n\nDz.Urz. UE L 169\nz 30.06.2017, s. 46\n");
        JsonNode answer = JsonMapper.shared().readTree(run.perform("lint", file, "--json").output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/lint-output.schema.json").text()).validate(answer)
        );
        assertEquals(expected, matching(answer, "Polish.PromulgationReference").size());
        assertEquals(List.of(), matching(answer, "Convention.SentenceSpacing"));
    }

    private static List<JsonNode> matching(JsonNode answer, String rule) {
        return answer.get("findings").valueStream()
            .filter(finding -> finding.get("rule").asString().equals(rule)).toList();
    }
}
