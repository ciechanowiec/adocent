package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The default pipeline reads a wrapped link as one link, accepts it with its caret, and reports a
 * relative link to another document written without the caret, in the included file that wrote it.
 * A tilde in a sentence marks where its link text wraps onto the next source line.
 */
class LinkCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ADDRESS = "https://example.com/gates";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The gate is open.footnote|The gate follows https://example.com/gates[the gate standard~per site^].",
            "pl|Brama jest otwarta.footnote|Brama spełnia https://example.com/gates[normę bram dla każdego~terenu^]."
        }
    )
    @SneakyThrows
    void acceptsAWrappedCaretedLinkAndReportsARelativeLinkWithoutCaret(
        String language, String claim, String sentence, @TempDir Path root
    ) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        int closing = original.indexOf('\n', original.indexOf(claim));
        String wrapped = " " + sentence.replace('~', '\n');
        Files.writeString(input, original.substring(0, closing) + wrapped + original.substring(closing));
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        String relative = wrapped.replace(ADDRESS, "link:plans/gates.html").replace("^]", "]");
        String changed = original.substring(0, closing) + relative + original.substring(closing);
        Files.writeString(input, changed);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, language);
        assertEquals(
            List.of("Markup.ExternalLinkTarget"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        JsonNode finding = findings.getFirst();
        int lineStart = original.lastIndexOf('\n', closing - 1) + 1;
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(original.substring(0, closing).lines().count(), finding.get("line").asLong());
        assertEquals(closing - lineStart + relative.indexOf("link:") + 1, finding.get("column").asInt());
        Files.writeString(input, original);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }

    @Test
    @SneakyThrows
    void leavesTheDefaultAboutFragmentWithoutLinkFindings(@TempDir Path root) {
        Outcome outcome = defaultDocumentLinted(root);
        List<String> rules = new ObjectMapper().readTree(outcome.output()).valueStream()
            .map(row -> row.get("rule").asString())
            .filter(rule -> rule.startsWith("Markup."))
            .toList();
        assertEquals(List.of(), rules, outcome.output() + outcome.diagnostics());
    }

    private static Outcome defaultDocumentLinted(Path root) {
        new CommandGit(root).perform("init", "-q");
        CommandRun run = new CommandRun(root).initialized();
        BuiltInDefaults defaults = new BuiltInDefaults();
        run.document(
            "notes.adoc",
            "= Notes%n%s%n%n%s%n%nThe gate is open.%n%n%s%n%n%s%n".formatted(
                defaults.fragment("header").orElseThrow(), defaults.fragment("htmlPreamble").orElseThrow(),
                defaults.fragment("about").orElseThrow(), defaults.fragment("htmlFooter").orElseThrow()
            )
        );
        return run.perform("lint", "notes.adoc", "--json");
    }
}
