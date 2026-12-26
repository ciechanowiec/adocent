package eu.ciechanowiec.adocent.preview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.RenderFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.StateUnseen;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ExchangeTest {

    private static final long UPDATE = 7;

    private static final String HTML = "<p>A \"quoted\"\nline</p>";

    private static final String OBJECT = "0123456789abcdef0123456789abcdef01234567";

    @Test
    void carriesARequestAcrossOneLineUnchanged() {
        UpdateRequest request = new UpdateRequest(
            UPDATE, FileDigests.of(Map.of("README.adoc", "abc", ".adocent/adocent.yaml", FileDigest.ABSENT))
        );
        String line = request.line();
        assertEquals(1, line.lines().count(), line);
        assertEquals(request, UpdateRequest.of(line));
    }

    @Test
    void carriesTheCommittedObjectsARequestHoldsAcrossOneLine() {
        UpdateRequest request = new UpdateRequest(
            UPDATE, FileDigests.of(Map.of("README.adoc", "abc")), Set.of(
                OBJECT, "fedcba9876543210fedcba9876543210fedcba98"
            )
        );
        UpdateRequest read = UpdateRequest.of(request.line());
        assertEquals(request.committed(), read.committed());
        assertEquals(request, read);
    }

    @Test
    void readsARequestNamingNoCommittedObjectsAsOneHoldingNone() {
        assertEquals(Set.of(), UpdateRequest.of("{\"update\":1,\"files\":{}}").committed());
        assertEquals(
            Set.of(OBJECT), UpdateRequest.of("{\"update\":1,\"files\":{},\"committed\":[\"%s\",3]}".formatted(OBJECT))
                .committed()
        );
    }

    @Test
    void carriesARenderingAcrossOneLineUnchanged() {
        JsonNode marks = JsonMapper.shared().readTree("[[\"README.adoc\",3],[\"chapter.adoc\",1]]");
        JsonNode changes = JsonMapper.shared().readTree(
            "[{\"path\":\"README.adoc\",\"line\":3,\"count\":1,\"removed\":1,\"was\":[\"Old\"],\"now\":[\"New\"]}]"
        );
        JsonNode pictures = JsonMapper.shared().readTree(
            "[{\"path\":\"images/a.png\",\"was\":\"%s\",\"uses\":[[\"README.adoc\",4]]}]".formatted(OBJECT)
        );
        JsonNode blobs = JsonMapper.shared().readTree("{\"%s\":\"iVBORw0K\"}".formatted(OBJECT));
        Rendered rendered = new Rendered(
            UPDATE, HTML, marks, List.of("README.adoc", "images/a.png"), changes, pictures, blobs
        );
        String line = rendered.line();
        assertEquals(1, line.lines().count(), line);
        assertEquals(rendered, WorkerAnswer.of(line));
    }

    @Test
    void readsARenderingAnsweredWithoutChangesAsOneWithNone() {
        String line = "{\"update\":1,\"answer\":\"rendered\",\"html\":\"<p>x</p>\",\"marks\":[],\"files\":[]}";
        Rendered rendered = assertInstanceOf(Rendered.class, WorkerAnswer.of(line));
        assertTrue(rendered.changes().isArray(), rendered.changes().toString());
        assertTrue(rendered.changes().isEmpty(), rendered.changes().toString());
        assertTrue(rendered.pictures().isArray(), rendered.pictures().toString());
        assertTrue(rendered.pictures().isEmpty(), rendered.pictures().toString());
        assertTrue(rendered.blobs().isObject(), rendered.blobs().toString());
        assertTrue(rendered.blobs().isEmpty(), rendered.blobs().toString());
    }

    @Test
    void readsPicturesAndBlobsOfTheWrongShapeAsNone() {
        String line = "{\"update\":1,\"answer\":\"rendered\",\"html\":\"\",\"marks\":[],\"files\":[],"
            + "\"pictures\":{\"path\":\"a.png\"},\"blobs\":[\"x\"]}";
        Rendered rendered = assertInstanceOf(Rendered.class, WorkerAnswer.of(line));
        assertEquals(JsonMapper.shared().createArrayNode(), rendered.pictures());
        assertEquals(JsonMapper.shared().createObjectNode(), rendered.blobs());
    }

    @Test
    void carriesEveryOtherAnswerAcrossOneLineUnchanged() {
        JsonNode findings = JsonMapper.shared().readTree("[{\"path\":\"README.adoc\",\"line\":2}]");
        List<WorkerAnswer> answers = List.of(
            new RenderFailed(UPDATE, "The document stopped\nhere"),
            new StateUnseen(UPDATE),
            new Linted(UPDATE, findings),
            new LintFailed(UPDATE, "The vocabulary is missing")
        );
        assertEquals(answers, answers.stream().map(WorkerAnswer::line).map(WorkerAnswer::of).toList());
    }

    @Test
    void keepsNoHoldOnTheFilesARenderingWasMadeWith() {
        List<String> files = new ArrayList<>(List.of("README.adoc"));
        Rendered rendered = new Rendered(
            UPDATE, HTML, JsonMapper.shared().createArrayNode(), files, JsonMapper.shared().createArrayNode(),
            JsonMapper.shared().createArrayNode(), JsonMapper.shared().createObjectNode()
        );
        files.add("chapter.adoc");
        assertEquals(List.of("README.adoc"), rendered.files());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "[1, 2]", "{\"update\": 1, \"answer\": \"applauded\"}"})
    void refusesALineHoldingNoAnswer(String line) {
        FailedRunException refused = assertThrows(FailedRunException.class, () -> WorkerAnswer.of(line));
        assertTrue(String.valueOf(refused.getMessage()).contains(line), refused.getMessage());
    }
}
