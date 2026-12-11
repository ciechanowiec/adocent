package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

/**
 * Real command answers satisfy the schemas the manual includes.
 */
class OutputContractTest {

    @Test
    void describesTheEffectiveRuleAnswer(@TempDir Path workspace) {
        Outcome answer = CommandRun.inRepositoryAt(workspace).initialized().perform("rules", "--json");
        assertEquals(ExitCode.COMPLETED, answer.code(), answer.written());
        assertTrue(valid("rules", answer.output()), answer.output());
    }

    @Test
    @SneakyThrows
    void describesALintAnswerContainingARealFinding(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        Files.writeString(workspace.resolve("example.adoc"), "= Example\n\nThe gate is is open.\n");
        Outcome answer = run.perform("lint", "example.adoc", "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, answer.code(), answer.written());
        assertTrue(valid("lint", answer.output()), answer.output());
    }

    private static boolean valid(String command, String answer) {
        String schema = new CarriedResource("/reference/" + command + "-output.schema.json").text();
        return SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schema)
            .validate(JsonMapper.shared().readTree(answer)).isEmpty();
    }
}
