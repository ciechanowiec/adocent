package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.OutputFormat;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class CommandCatalogTest {

    @Test
    void declaresExactlyTheFormatsTheConverterAccepts() {
        List<String> declared = new CarriedJson("commands").parsed().get("outputFormats")
            .valueStream().map(JsonNode::asString).toList();
        assertEquals(Arrays.stream(OutputFormat.values()).map(OutputFormat::label).toList(), declared);
        assertTrue(declared.stream().allMatch(name -> OutputFormat.named(name).label().equals(name)));
    }

    @Test
    void describesTheRuntimeExitCodes() {
        JsonNode declared = new CarriedJson("commands").parsed().get("exitCodes");
        assertEquals(ExitCode.COMPLETED.code(), declared.get("completed").get("code").asInt());
        assertEquals(ExitCode.ERROR_FINDINGS.code(), declared.get("errorFindings").get("code").asInt());
        assertEquals(ExitCode.FAILED.code(), declared.get("failed").get("code").asInt());
    }
}
