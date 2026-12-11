package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * A space ending one line of a document fails the lint command, and deleting it makes the run pass.
 *
 * <p>The run is the one an author performs, over an isolated repository that lints clean in both
 * languages. A space is added to the end of one line, the command is expected to fail with a finding
 * at that line, and the space is then taken away again. The line is first a line of an included file
 * and then the include directive of the document, which the expansion replaces with what it takes.
 */
class TrailingWhitespaceCommandTest {

    private static final String RULE = "Markup.TrailingWhitespace";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String DIRECTIVE = "include::../bibliography/entry.adoc[]";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void failsOnASpaceEndingALineAndPassesOnceItIsDeleted(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String document = ArchivedSourceProject.document(language);
        assertPasses(run, document);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        List<String> lines = original.lines().toList();
        String claim = "pl".equals(language) ? "Brama jest otwarta." : "The gate is open.";
        int index = lines.indexOf(lines.stream().filter(line -> line.startsWith(claim)).findFirst().orElseThrow());
        Files.writeString(included, original.replace(lines.get(index), lines.get(index) + " "));
        assertFails(run, document, new Place(INCLUDED, index + 1, lines.get(index).length() + 1));
        Outcome plain = run.perform("lint", document);
        assertEquals(ExitCode.ERROR_FINDINGS, plain.code(), plain.output() + plain.diagnostics());
        assertTrue(plain.output().contains(RULE), plain.output());
        Files.writeString(included, original);
        assertPasses(run, document);
        Path written = root.resolve(document);
        String outer = Files.readString(written);
        Files.writeString(written, outer.replace(DIRECTIVE, DIRECTIVE + " "));
        assertFails(run, document, new Place(document, 1, DIRECTIVE.length() + 1));
        Files.writeString(written, outer);
        assertPasses(run, document);
    }

    private static void assertPasses(CommandRun run, String document) {
        Outcome outcome = run.perform("lint", document, "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals(0, LintAnswer.findings(outcome.output()).size(), outcome.output());
    }

    private static void assertFails(CommandRun run, String document, Place expected) {
        Outcome outcome = run.perform("lint", document, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        JsonNode findings = LintAnswer.findings(outcome.output());
        assertEquals(1, findings.size(), outcome.output());
        JsonNode finding = findings.get(0);
        assertEquals(RULE, finding.get("rule").asString());
        assertEquals(
            expected,
            new Place(finding.get("path").asString(), finding.get("line").asInt(), finding.get("column").asInt())
        );
        assertEquals("error", finding.get("severity").asString());
    }

    /**
     * Where a finding stands: the file, relative to the repository root, and the line and column in it.
     *
     * @param path   the file the finding names
     * @param line   the one-based line number
     * @param column the one-based column number
     */
    private record Place(String path, int line, int column) {
    }
}
