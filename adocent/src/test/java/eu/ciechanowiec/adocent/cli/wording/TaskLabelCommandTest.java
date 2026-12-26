package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class TaskLabelCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    /*
     * A raw no-break space draws its own markup finding beside the one about the wording.
     */
    private static final char NO_BREAK = 0xA0;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Simple interest is charged daily.", "The region is simply connected.", "The task is simple.",
            "A simple task accepts one value.", "Moving the limb is painless.", "The nurse just left.",
            "Just file the report.", "Simply file the report.", "Merely file the report.",
            "The form is long. It's not simple for you to complete the task.",
            "Is it simple for you to complete the task?",
            "Building the bridge is simple in structure.",
            "The form is short. It's obvious how you can complete the task.",
            "The box is shut. It's obvious how to open the box because the diagram labels the latch.",
            "The guide says it's simple for you to complete the task."
        }
    )
    void acceptsThePermittedMeaningInTheDefaultPipeline(String sentence, @TempDir Path root) {
        assertEquals(List.of(), LintAnswer.findings(EnglishDescription.prepared(root, sentence), ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The form is short. It's simple for you to complete the task.|simple",
            "The form is short. It's" + NO_BREAK + "simple" + NO_BREAK + "for you to complete the task.|simple",
            "The task is trivial for you to perform.|trivial",
            "The form is short. It's _easy_ for you to finish this task.|easy",
            "Returning the parcel is straightforward - just follow the simple process.|straightforward",
            "Shipping the goods is effortless - follow the steps.|effortless"
        }
    )
    void rejectsTheCompleteEaseAssertionAtItsPhysicalSource(String sentence, String label, @TempDir Path root) {
        List<JsonNode> findings = LintAnswer.findings(EnglishDescription.prepared(root, sentence), ENGLISH);
        List<String> expected = sentence.indexOf(NO_BREAK) < 0 ? List.of("Prose.Patronizing")
            : List.of("Markup.NoBreakSpace", "Prose.Patronizing");
        assertEquals(expected, findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getLast().get("path").asString());
        assertEquals(sentence.indexOf(label) + 1, findings.getLast().get("column").asInt());
        assertEquals("error", findings.getLast().get("severity").asString());
    }

    @Test
    @SneakyThrows
    void mutatesOnlyThePolarityAndRestoresTheDefaultVerdict(@TempDir Path root) {
        String permitted = "The form is long. It's not simple for you to complete the task.";
        String forbidden = permitted.replace("not ", "");
        CommandRun run = EnglishDescription.prepared(root, permitted);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(permitted, forbidden));
        EnglishDescription.configured(run, forbidden);
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertEquals(List.of("Prose.Patronizing"), findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !line.equals(permitted)).count() + 1,
            findings.getFirst().get("line").asLong()
        );
        assertEquals(forbidden.indexOf("simple") + 1, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
        Files.writeString(input, original);
        EnglishDescription.configured(run, permitted);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }
}
