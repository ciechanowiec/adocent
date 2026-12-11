package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete normal verdicts reject a directive naming a tag its file does not declare, and restore.
 *
 * <p>The snippet is taken from a local code file by the tag the directive names. Naming the tag in
 * another spelling used to show an empty listing with nothing said, and the complete default run now
 * reports that directive where it was written, in English and in Polish, and nothing else.
 */
class IncludeTagCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String SAMPLE = """
        import json

        # tag::store_order[]
        def store_order(order):
            return json.dumps(order)
        # end::store_order[]
        """;

    private static final String SHOWN
        = "[source,python]\n----\ndef store_order(order):\n    return json.dumps(order)\n----";

    private static final String EMPTY = "[source,python]\n----\n----";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void reportsAnUndeclaredTagAtItsDirectiveAndRestoresTheCompleteVerdict(String language) {
        String declared = directive("store_order");
        CommandRun run = SentenceProject.prepared(this.root, language, declared);
        Files.writeString(this.root.resolve("bibliography/sample.py"), SAMPLE);
        SentenceProject.configured(run, language, SHOWN);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        Path file = this.root.resolve(INCLUDED);
        String original = Files.readString(file);
        String undeclared = directive("StoreOrder");
        Files.writeString(file, original.replace(declared, undeclared));
        SentenceProject.configured(run, language, EMPTY);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(1, findings.size(), findings.toString());
        JsonNode finding = findings.getFirst();
        assertEquals("Markup.RenderDiagnostics", finding.get("rule").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            Files.readAllLines(file).indexOf("include::sample.py[tag=StoreOrder]") + 1, finding.get("line").asInt()
        );
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(
            WordingCatalog.carried().formatted(
                MarkupBlockMessage.RENDERER_DIAGNOSTIC, "pl".equals(language) ? Language.POLISH : Language.ENGLISH,
                "The included file sample.py declares no tag 'StoreOrder'"
            ),
            finding.get("message").asString()
        );
        Files.writeString(file, original);
        SentenceProject.configured(run, language, SHOWN);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    private static String directive(String tag) {
        return "[source,python]%n----%ninclude::sample.py[tag=%s]%n----".formatted(tag);
    }
}
