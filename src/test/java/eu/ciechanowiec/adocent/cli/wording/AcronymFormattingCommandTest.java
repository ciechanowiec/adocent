package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class AcronymFormattingCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ACRONYM = "Terminology.Acronyms";

    private static final String SPELLING = "LanguageTool.MORFOLOGIK_RULE_EN_US";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "web application firewall (WAF)", "_web application firewall (WAF)_",
            "__web application firewall (WAF)__", "_web application firewall_ (WAF)",
            "web _application_ firewall (WAF)"
        }
    )
    @SneakyThrows
    void requiresTheSameExpansionThroughItalicLinkLabels(String label, @TempDir Path root) {
        String sentence = sentence(label);
        CommandRun run = SentenceProject.prepared(root, "en", sentence);
        assertEquals(List.of(), findings(run));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String changed = sentence.replace("firewall (", "gateway (").replace("firewall_ (", "gateway_ (");
        Files.writeString(input, original.replace(sentence, changed));
        SentenceProject.configured(run, "en", changed);
        List<JsonNode> raised = findings(run);
        assertEquals(
            List.of(ACRONYM, ACRONYM), raised.stream()
                .map(finding -> finding.get("rule").asString()).sorted().toList()
        );
        assertEquals(
            List.of(INCLUDED), raised.stream().map(finding -> finding.get("path").asString())
                .distinct().toList()
        );
        assertEquals(
            List.of(original.lines().takeWhile(line -> !line.equals(sentence)).count() + 1),
            raised.stream().map(finding -> finding.get("line").asLong()).distinct().toList()
        );
        assertEquals(
            List.of(changed.indexOf("WAF") + 1, changed.lastIndexOf("WAF") + 1), raised.stream()
                .map(finding -> finding.get("column").asInt()).distinct().sorted().toList()
        );
        Files.writeString(input, original);
        SentenceProject.configured(run, "en", sentence);
        assertEquals(List.of(), findings(run));
    }

    @Test
    void reportsAnEarlierUseEvenWhenTheLaterExpansionIsItalicized(@TempDir Path root) {
        String sentence = "WAF filters requests. " + sentence("_web application firewall (WAF)_");
        List<JsonNode> raised = findings(SentenceProject.prepared(root, "en", sentence));
        assertEquals(List.of(ACRONYM), raised.stream().map(finding -> finding.get("rule").asString()).toList());
        assertEquals(1, raised.getFirst().get("column").asInt());
        assertEquals(INCLUDED, raised.getFirst().get("path").asString());
    }

    @Test
    void retainsARealMisspellingInsideTheItalicizedExpansion(@TempDir Path root) {
        String sentence = sentence("_web application firewaall (WAF)_");
        List<JsonNode> raised = findings(SentenceProject.prepared(root, "en", sentence));
        assertEquals(List.of(SPELLING), raised.stream().map(finding -> finding.get("rule").asString()).toList());
        assertEquals(sentence.indexOf("firewaall") + 1, raised.getFirst().get("column").asInt());
        assertEquals(INCLUDED, raised.getFirst().get("path").asString());
    }

    private static String sentence(String label) {
        return "The https://example.com/firewall[" + label + "^] protects the site. WAF filters requests.";
    }

    private static List<JsonNode> findings(CommandRun run) {
        return LintAnswer.findings(run, "en").stream()
            .filter(finding -> Set.of(ACRONYM, SPELLING).contains(finding.get("rule").asString())).toList();
    }
}
