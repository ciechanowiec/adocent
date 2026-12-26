package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default commands share Unicode declarations with one-line xrefs and source citations.
 */
class DeclarationCommandTest {

    private static final String FIRST = "bibliography/first.adoc";

    private static final String CANDIDATE = "bibliography/candidate.adoc";

    private static final String QUOTE = "The gate is open.";

    private static final String DISPLAYED_OPENING = "[source,asciidoc]\n----\n";

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            en, zrodlo-2026
            pl, zrodlo-2026
            en, zolc-zrodla
            pl, zolc-zrodla
            """
    )
    @SneakyThrows
    void resolvesIdentifiersAndRejectsOnlyTheirCaseMutation(
        String language, String identifier, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language, identifier);
        String name = "notes.%s.adoc".formatted(language);
        assertClean(run.perform("lint", name, "--json"));
        Path document = root.resolve(name);
        Path entry = root.resolve(FIRST);
        String originalDocument = Files.readString(document);
        String originalEntry = Files.readString(entry);
        String changed = identifier.toUpperCase(Locale.ROOT);
        Files.writeString(document, originalDocument.replace(identifier, changed));
        Files.writeString(entry, originalEntry.replace(identifier, changed));
        Outcome rejected = run.perform("lint", name, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        assertEquals(2, findings.size(), rejected.output());
        assertEquals(
            Set.of("Citation.BibliographyFormat", "Markup.AnchorFormat"),
            Set.of(findings.get(0).get("rule").asString(), findings.get(1).get("rule").asString())
        );
        for (JsonNode finding : findings) {
            assertLocation(finding, FIRST, finding.get("rule").asString().startsWith("Markup") ? 3 : 1);
        }
        Files.writeString(document, originalDocument);
        Files.writeString(entry, originalEntry);
        assertClean(run.perform("lint", name, "--json"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void diagnosesAnUncitedCandidateWithoutResolvingItOrLintingItsMetadata(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language, "record");
        String name = "notes.%s.adoc".formatted(language);
        Path candidate = root.resolve(CANDIDATE);
        String displayed = Files.readString(candidate);
        assertClean(run.perform("lint", name, "--json"));
        Files.writeString(candidate, displayed.replace(DISPLAYED_OPENING, "").replace("----\n", ""));
        Outcome rejected = run.perform("lint", name, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        assertEquals(3, findings.size(), rejected.output());
        JsonNode finding = findings.get(0);
        boolean polish = Language.POLISH.label().equals(language);
        assertEquals("Citation.BibliographyFormat", finding.get("rule").asString());
        assertEquals(
            polish ? "Pozycja wykazu źródeł nie ma etykiety odwołania"
                : "The bibliography entry declares no reference label",
            finding.get("message").asString()
        );
        assertLocation(finding, CANDIDATE, 1);
        for (int index = 1; index < findings.size(); index += 1) {
            JsonNode field = findings.get(index);
            assertEquals("Citation.BibliographyFormat", field.get("rule").asString());
            assertEquals(
                polish
                    ? "Zapisz każde pole źródła z wartością w osobnym wierszu źródłowym, bez wspólnej ani dołączonej "
                        + "treści"
                    : "Each source field and its value must occupy one physical source line "
                        + "without shared or attached content", field.get("message").asString()
            );
            assertEquals(CANDIDATE, field.get("path").asString());
            assertEquals(index + 2, field.get("line").asInt());
            assertEquals(1, field.get("column").asInt());
            assertEquals("error", field.get("severity").asString());
        }
        Files.writeString(candidate, displayed);
        assertClean(run.perform("lint", name, "--json"));
    }

    @SneakyThrows
    private static void assertClean(Outcome outcome) {
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals(0, LintAnswer.findings(outcome.output()).size(), outcome.output());
    }

    private static void assertLocation(JsonNode finding, String path, int column) {
        assertEquals(path, finding.get("path").asString());
        assertEquals(1, finding.get("line").asInt());
        assertEquals(column, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String language, String identifier) {
        GitCommand git = new GitCommand(root);
        git.said("init", "-q");
        CommandRun run = new CommandRun(root).initialized();
        run.configured("document:\n  about: |-\n" + about(language).indent(4) + "rules: {}\n");
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\n");
        Files.createDirectories(root.resolve("bibliography"));
        Files.writeString(root.resolve(FIRST), entry(language, identifier, "Record"));
        Files.writeString(root.resolve("bibliography/second.adoc"), entry(language, "copy", "Copy"));
        Files.writeString(
            root.resolve(CANDIDATE), DISPLAYED_OPENING + entry(language, "broken", "")
                .replace(
                    new SourceNotation(language).field("Title") + ":: Record", new SourceNotation(language).field(
                        "Title"
                    ) + "::"
                ) + "----\n"
        );
        run.document("notes.%s.adoc".formatted(language), text(language, identifier));
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record declaration controls");
        return run;
    }

    private static String entry(String language, String identifier, String label) {
        String date = "pl".equals(language) ? "21 września 2026 r." : "21 September 2026";
        String shown = label.isEmpty() ? "Record" : label;
        return new SourceNotation(language).fields(
            (". [[%s,%s]]_%s_%n[horizontal.source-fields]%nTitle:: Record"
                + "%nStatus:: unknown%nRequest of:: %s%nBy:: email%n")
                .formatted(identifier, label, shown, date)
        );
    }

    private static String text(String language, String identifier) {
        BuiltInDefaults defaults = new BuiltInDefaults();
        String title = "pl".equals(language) ? "Notatki" : "Notes";
        String claim = ("pl".equals(language)
            ? "xref:#%s[Brama] jest otwarta."
            : "xref:#%s[The gate] is open.").formatted(identifier);
        String written = "= %s%n%s%n%n%s%n%n%sfootnote:gate[<<%s>>, line 1: \"+%s+\"; <<copy>>, line 1: \"+%s+\".]%n%n"
            .formatted(
                title, fragment(defaults, "header") + "\n:lang: " + language, fragment(defaults, "htmlPreamble"), claim,
                identifier, QUOTE, QUOTE
            )
            + about(language) + "\n\n[[sources]]\n== " + ("pl".equals(language) ? "Źródła" : "Sources")
            + "\n\ninclude::bibliography/first.adoc[]\n\n"
            + "include::bibliography/second.adoc[]\n\ninclude::bibliography/candidate.adoc[]\n\n"
            + fragment(defaults, "htmlFooter") + "\n";
        return new SourceNotation(language).citation(written);
    }

    private static String about(String language) {
        return "pl".equals(language)
            ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
    }

    private static String fragment(BuiltInDefaults defaults, String name) {
        return defaults.fragment(name).orElseThrow();
    }
}
