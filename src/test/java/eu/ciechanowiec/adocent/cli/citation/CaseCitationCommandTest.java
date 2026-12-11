package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Current-source command answers expose the case convention and validate against the carried schemas.
 */
class CaseCitationCommandTest {

    @Test
    void reportsThePolishConventionAndPublishesItsRegistryContract(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes.pl.adoc";
        run.document(document, "= Dokument\n\nSąd rozpoznał sprawę (III CZP 74/18).\n");
        Outcome malformed = run.perform("lint", document, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, malformed.code(), malformed.diagnostics());
        JsonNode answer = assertSchema(malformed, "lint-output");
        assertTrue(
            answer.get("findings").valueStream().anyMatch(
                finding -> "Polish.CaseCitation".equals(finding.get("rule").asString())
            )
        );
        run.document(document, "= Dokument\n\nSąd rozpoznał sprawę z 7 marca 2019 r. (III CZP 74/18).\n");
        JsonNode repaired = assertSchema(run.perform("lint", document, "--json"), "lint-output");
        assertFalse(
            repaired.get("findings").valueStream().anyMatch(
                finding -> List.of("Polish.CaseCitation", "Terminology.Acronyms")
                    .contains(finding.get("rule").asString())
            )
        );
        JsonNode rules = assertSchema(run.perform("rules", "--json"), "rules-output");
        JsonNode rule = rules.valueStream().filter(item -> "Polish.CaseCitation".equals(item.get("id").asString()))
            .findFirst().orElseThrow();
        assertTrue(rule.get("applicable").get("pl").asBoolean());
        assertFalse(rule.get("applicable").get("en").asBoolean());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsTheSharedReportSeriesNotationThroughTheCompiledCommand(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        String body = language == Language.POLISH ? "Sąd przywołał LEX nr 123." : "The court cited LEX nr 123.";
        run.document(document, "= Document\n\n" + body + "\n");
        JsonNode answer = assertSchema(run.perform("lint", document, "--json"), "lint-output");
        assertTrue(
            answer.get("findings").valueStream().anyMatch(
                finding -> "Source.FieldSchema".equals(finding.get("rule").asString())
                    && finding.get("message").asString()
                        .contains(language == Language.ENGLISH ? "source record" : "wykazie źródeł")
            )
        );
    }

    private static JsonNode assertSchema(Outcome outcome, String schema) {
        JsonNode answer = JsonMapper.shared().readTree(outcome.output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/" + schema + ".schema.json").text()).validate(answer)
        );
        return answer;
    }
}
