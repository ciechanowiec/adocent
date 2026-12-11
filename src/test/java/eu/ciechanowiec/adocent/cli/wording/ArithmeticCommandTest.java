package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * The default pipeline accepts a calculation written out with its correct result and reports the
 * same calculation with a wrong result, in the notation and the included file that wrote it.
 */
class ArithmeticCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RIGHT = "20";

    private static final String WRONG = "21";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The gate is open.footnote|The gate has 20 posts: 1,250 / 62.5 = 20.",
            "pl|Brama jest otwarta.footnote|Brama ma 20 słupków: 1250 / 62,5 = 20."
        }
    )
    @SneakyThrows
    void acceptsTheCorrectResultAndReportsTheWrongOne(
        String language, String claim, String sentence, @TempDir Path root
    ) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        int closing = original.indexOf('\n', original.indexOf(claim));
        Files.writeString(input, original.substring(0, closing) + " " + sentence + original.substring(closing));
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String calculation = sentence.substring(sentence.indexOf(':') + 2, sentence.lastIndexOf('.'));
        String written = calculation.substring(0, calculation.length() - RIGHT.length()) + WRONG;
        String changed = original.substring(0, closing) + " " + sentence.replace(calculation, written)
            + original.substring(closing);
        Files.writeString(input, changed);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(
            List.of("Convention.Arithmetic"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        JsonNode finding = findings.getFirst();
        int lineStart = original.lastIndexOf('\n', closing - 1) + 1;
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            changed.lines().takeWhile(line -> !line.contains(written)).count() + 1, finding.get("line").asLong()
        );
        assertEquals(closing - lineStart + sentence.indexOf(':') + 4, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        String expected = "pl".equals(language) ? "'%s' podaje %s, ale zapisane obliczenie daje %s"
            : "'%s' states %s, but the written calculation gives %s";
        assertEquals(expected.formatted(written, WRONG, RIGHT), finding.get("message").asString());
        Files.writeString(input, original);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }
}
