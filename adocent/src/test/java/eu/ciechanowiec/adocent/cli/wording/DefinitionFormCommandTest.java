package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DefinitionFormCommandTest {

    @ParameterizedTest
    @CsvSource({"on,on", "off,on", "on,off", "off,off"})
    void selectsDefinitionAndActChecksIndependently(String definition, String act, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(
            "rules:\n  Polish.DefinitionForm: " + definition + "\n  Polish.ActAbbreviation: " + act + "\n"
                + CommandRun.FRAGMENT_RULES
        );
        run.document(
            "names.pl.adoc", """
                = Dokument

                Kodeks cywilny (dalej: k.c.) reguluje umowy. Przepis art. 5 k.c. określa wyjątek.
                """
        );
        JsonNode answer = assertSchema(run.perform("lint", "names.pl.adoc", "--json"));
        assertEquals("on".equals(definition) ? 1 : 0, matching(answer, "Polish.DefinitionForm").size());
        assertEquals("on".equals(act) ? 2 : 0, matching(answer, "Polish.ActAbbreviation").size());
        assertTrue(
            matching(answer, "Polish.ActAbbreviation").stream()
                .noneMatch(finding -> finding.get("message").asString().contains("Kodeks"))
        );
    }

    @Test
    void definitionsProtectOnlyTermAndHeadingCaseEvenWhenTheFormCheckIsOff(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured("rules:\n  Polish.DefinitionForm: off\n" + CommandRun.FRAGMENT_RULES);
        run.document(
            "names.pl.adoc", """
                = Dokument

                ABC sp. z o.o. (Spółka) zawiera umowę. Zasada odpowiedzialności (Bona fide) jest istotna.

                == Umowy Spółki

                Dokument opisuje umowy Spółki. Dokument opisuje umowy spółki.
                """
        );
        JsonNode answer = assertSchema(run.perform("lint", "names.pl.adoc", "--json"));
        assertEquals(List.of(), matching(answer, "Terminology.TermForm"));
        assertEquals(List.of(), matching(answer, "Polish.HeadingSentenceCase"));
        assertEquals(1, matching(answer, "Polish.LegalLatin").size());
    }

    private static List<JsonNode> matching(JsonNode answer, String rule) {
        return answer.get("findings").valueStream()
            .filter(finding -> finding.get("rule").asString().equals(rule)).toList();
    }

    private static JsonNode assertSchema(Outcome outcome) {
        JsonNode answer = JsonMapper.shared().readTree(outcome.output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/lint-output.schema.json").text()).validate(answer)
        );
        return answer;
    }
}
