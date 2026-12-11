package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CarriedJsonTest {

    @Test
    void mapsEverySelectableLanguageToOneGuidelineAndOneReviewRuleList(@TempDir Path workspace) {
        List<JsonNode> selectable = new CarriedJson("project-files").parsed().get("files").valueStream()
            .filter(entry -> entry.has("guidelineLanguage")).toList();
        Set<String> languages = JsonMapper.shared().readTree(
            new CarriedResource("/reference/adocent.schema.json").text()
        ).get("properties").get("guidelines").get("items").get("enum").valueStream()
            .map(JsonNode::asString).collect(Collectors.toSet());
        Map<String, Set<String>> kinds = selectable.stream().collect(
            Collectors.groupingBy(
                entry -> entry.get("guidelineLanguage").asString(),
                Collectors.mapping(entry -> kind(entry.get("path").asString()), Collectors.toSet())
            )
        );
        assertEquals(languages, kinds.keySet());
        assertTrue(kinds.values().stream().allMatch(Set.of("guideline", "rules")::equals), kinds.toString());
        assertEquals(languages.size() * 2, selectable.size());
        assertTrue(selectable.stream().allMatch(entry -> "controlled".equals(entry.get("policy").asString())));
        assertTrue(selectable.stream().allMatch(entry -> bundled(entry.get("path").asString(), workspace)));
    }

    private static boolean bundled(String path, Path workspace) {
        InitializationResource resource = new InitializationResource(path);
        ProjectRepository repository = new ProjectRepository(workspace);
        SafePath target = repository.required(workspace.resolve(path.replace('/', '-')));
        resource.copiedTo(repository, target);
        return resource.matches(target.value());
    }

    private static String kind(String path) {
        return path.startsWith("README-guideline-writing") ? "guideline" : path.replaceAll(".*/|\\..*", "");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "commands", "project-files", "source-records", "source-formats", "languagetool-policy",
            "polish-legal-notation"
        }
    )
    void readsTheBundledUsageCatalog(String name) {
        JsonNode catalog = new CarriedJson(name).parsed();
        assertTrue(catalog.isObject());
        assertFalse(catalog.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "null", "{}", "[]", "{\"categories\":[],\"categories\":[]}"})
    void refusesUnreadableOrIncompleteDistributionData(String text) {
        assertThrows(FailedRunException.class, () -> new CarriedJson("languagetool-policy").parsed(text));
    }

    @Test
    void preservesTheDocumentedFormatOrder() {
        assertEquals(
            List.of("html", "pdf", "docx"),
            new CarriedJson("commands").parsed().get("outputFormats").valueStream().map(JsonNode::asString).toList()
        );
    }

    @Test
    void refusesAnUndeclaredCatalog() {
        assertThrows(FailedRunException.class, () -> new CarriedJson("unknown").parsed("{}"));
    }
}
