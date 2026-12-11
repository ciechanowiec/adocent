package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * The default pipeline reads a wrapped link as one link, accepts it with its caret, and reports a
 * relative link to another document written without the caret, in the included file that wrote it.
 * A tilde in a sentence marks where its link text wraps onto the next source line.
 */
class LinkCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ADDRESS = "https://example.com/gates";

    private static final String TARGET = "Markup.ExternalLinkTarget";

    /*
     * Each styled link, written over the hyphenated address and then the plain one, with the rules
     * the sentence holding it is expected to raise.
     */
    private static final Map<String, List<String>> STYLED = styled();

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
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        ArchivedSourceProject.allowingLineBreaks(run, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        int closing = original.indexOf('\n', original.indexOf(claim));
        String wrapped = " " + sentence.replace('~', '\n');
        Files.writeString(input, original.substring(0, closing) + wrapped + original.substring(closing));
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String relative = wrapped.replace(ADDRESS, "link:plans/gates.html").replace("^]", "]");
        String changed = original.substring(0, closing) + relative + original.substring(closing);
        Files.writeString(input, changed);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(
            List.of("Markup.ExternalLinkTarget"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        JsonNode finding = findings.getFirst();
        int lineStart = original.lastIndexOf('\n', closing - 1) + 1;
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(original.substring(0, closing).lines().count(), finding.get("line").asLong());
        assertEquals(closing - lineStart + relative.indexOf("link:") + 1, finding.get("column").asInt());
        Files.writeString(input, original);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    /*
     * Italics and bold slant or weigh the words a link shows and leave the address naming them, so a
     * grammar checker reading the sentence is handed the shown words alone, with the link prefix or
     * without it, over either scheme and whether the address holds a hyphen or not. The missing caret
     * is then the only fault of a link in italics, and bold answers only to its own rule besides.
     */
    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void readsALinkInItalicsOrBoldAsTheWordsItShows(String language, @TempDir Path root) {
        boolean polish = "pl".equals(language);
        String claim = polish ? "Brama jest otwarta." : "The gate is open.";
        String sentence = polish ? " Zgłoś się na ~ lub w centrum." : " The gate guide is at ~ or at the office.";
        List<String> hosts = polish ? List.of("wojsko-polskie.pl", "wojsko.pl") : List.of(
            "gate-guide.org", "gates.org"
        );
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        for (Map.Entry<String, List<String>> link : STYLED.entrySet()) {
            String written = link.getKey().formatted(hosts.getFirst(), hosts.getLast());
            String line = sentence.replace("~", written);
            int closing = original.indexOf('\n', original.indexOf(claim));
            Files.writeString(input, original.substring(0, closing) + line + original.substring(closing));
            List<JsonNode> findings = LintAnswer.findings(run, language);
            assertEquals(
                link.getValue(), findings.stream().map(row -> row.get("rule").asString()).toList(), written
            );
            int marks = written.length() - written.replaceFirst("^[_*]+", "").length();
            int column = closing - original.lastIndexOf('\n', closing - 1) + line.indexOf(written) + marks;
            findings.stream().filter(row -> TARGET.equals(row.get("rule").asString()))
                .forEach(row -> assertEquals(column, row.get("column").asInt(), written));
        }
        Files.writeString(input, original);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @Test
    @SneakyThrows
    void leavesTheDefaultAboutFragmentWithoutLinkFindings(@TempDir Path root) {
        Outcome outcome = defaultDocumentLinted(root);
        List<String> rules = LintAnswer.findings(outcome.output()).valueStream()
            .map(row -> row.get("rule").asString())
            .filter(rule -> rule.startsWith("Markup."))
            .toList();
        assertEquals(List.of(), rules, outcome.output() + outcome.diagnostics());
    }

    private static Map<String, List<String>> styled() {
        Map<String, List<String>> styled = new LinkedHashMap<>();
        styled.put("_http://%1$s[%1$s]_", List.of(TARGET));
        styled.put("_link:http://%1$s[%1$s]_", List.of(TARGET));
        styled.put("_https://%1$s[%1$s]_", List.of(TARGET));
        styled.put("__http://%1$s[%1$s]__", List.of(TARGET));
        styled.put("__https://%1$s[%1$s]__", List.of(TARGET));
        styled.put("*http://%1$s[%1$s]*", List.of("Markup.InlineFormatting", TARGET));
        styled.put("_http://%2$s[%2$s]_", List.of(TARGET));
        styled.put("_https://%1$s[%1$s^]_", List.of());
        styled.put("_link:https://%2$s[%2$s^]_", List.of());
        return styled;
    }

    private static Outcome defaultDocumentLinted(Path root) {
        new GitCommand(root).said("init", "-q");
        CommandRun run = new CommandRun(root).initialized();
        BuiltInDefaults defaults = new BuiltInDefaults();
        run.document(
            "notes.adoc",
            "= Notes%n%s%n%n%s%n%nThe gate is open.%n%n%s%n%n%s%n".formatted(
                defaults.fragment("header").orElseThrow() + "\n:lang: en", defaults.fragment("htmlPreamble")
                    .orElseThrow(),
                defaults.fragment("about").orElseThrow(), defaults.fragment("htmlFooter").orElseThrow()
            )
        );
        return run.perform("lint", "notes.adoc", "--json");
    }
}
