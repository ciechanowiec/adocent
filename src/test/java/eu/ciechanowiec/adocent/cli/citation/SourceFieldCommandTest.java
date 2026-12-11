package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Default English and Polish verdicts distinguish supplied blank source fields from valid values.
 */
class SourceFieldCommandTest {

    private static final String LINT = "lint";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String BYTES = "The gate is open.";

    private static final String DIGEST = "d60bbe80dfe546f858196df9fd6c6afad3871be37139d61c1c1e67cf2b9c7e87";

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            en, ARCHIVED_FILE
            en, WEB_SOURCE
            en, REQUEST
            en, NOT_ARCHIVABLE
            pl, ARCHIVED_FILE
            pl, WEB_SOURCE
            pl, REQUEST
            pl, NOT_ARCHIVABLE
            """
    )
    @SneakyThrows
    void changesOneFieldAndRestoresTheDefaultVerdict(String language, SourceClass kind, @TempDir Path root) {
        CommandRun run = prepared(root, language, kind);
        String document = "documents/notes.%s.adoc".formatted(language);
        Outcome control = run.perform(LINT, document, "--json");
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String key = new SourceNotation(language).field(key(kind));
        // The blank field ends at its colons, since a space after them is a defect of its own.
        String changed = original.replaceFirst("(?m)^" + key + "::.*$", key + "::");
        Files.writeString(included, changed);
        Outcome rejected = run.perform(LINT, document, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        int line = original.lines().takeWhile(text -> !text.startsWith(key + "::")).toList().size() + 1;
        assertFindings(findings, line, kind);
        Outcome plain = run.perform(LINT, document);
        assertEquals(rejected.code(), plain.code());
        assertTrue(plain.output().contains(INCLUDED), plain.output());
        assertTrue(plain.output().contains("  " + line + ":1"), plain.output());
        assertTrue(
            plain.output().contains(new SourceNotation(language).said(SourceSchemaMessage.FIELD_BLANK, key)),
            plain.output()
        );
        Files.writeString(included, original);
        Outcome restored = run.perform(LINT, document, "--json");
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    @ParameterizedTest
    @CsvSource({"en, Archived as", "en, SHA-256", "pl, Archived as", "pl, SHA-256"})
    @SneakyThrows
    void rejectsOnlyTheUnmarkedLiteralAndRestoresItsDefaultVerdict(String language, String named, @TempDir Path root) {
        CommandRun run = prepared(root, language, SourceClass.ARCHIVED_FILE);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included).replace("Paper index of records", "server.conf");
        Files.writeString(included, original);
        String document = "documents/notes.%s.adoc".formatted(language);
        Outcome control = run.perform(LINT, document, "--json");
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        String key = new SourceNotation(language).field(named);
        String field = original.lines().filter(line -> line.startsWith(key + "::")).findFirst().orElseThrow();
        Files.writeString(included, original.replace(field, field.replace("`", "")));
        Outcome rejected = run.perform(LINT, document, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        assertEquals(1, findings.size(), findings.toString());
        int line = original.lines().takeWhile(text -> !text.startsWith(key + "::")).toList().size() + 1;
        assertFinding(findings.get(0), line, "Source.FieldSchema");
        Outcome plain = run.perform(LINT, document);
        assertEquals(rejected.code(), plain.code(), plain.output() + plain.diagnostics());
        assertTrue(plain.output().contains(INCLUDED), plain.output());
        assertTrue(plain.output().contains("  " + line + ":1"), plain.output());
        assertTrue(plain.output().contains(findings.get(0).get("message").asString()), plain.output());
        assertEquals(BYTES, Files.readString(root.resolve(ARCHIVE)));
        Files.writeString(included, original);
        Outcome restored = run.perform(LINT, document, "--json");
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
        assertEquals(BYTES, Files.readString(root.resolve(ARCHIVE)));
    }

    private static void assertFindings(JsonNode findings, int line, SourceClass kind) {
        boolean shared = kind == SourceClass.ARCHIVED_FILE;
        assertEquals(shared ? 3 : 1, findings.size(), findings.toString());
        JsonNode finding = findings.get(shared ? 1 : 0);
        assertFinding(finding, line, "Source.FieldSchema");
        if (shared) {
            assertFinding(findings.get(0), line, "Citation.BibliographyFormat");
            assertFinding(findings.get(2), line + 1, "Citation.BibliographyFormat");
        }
    }

    private static void assertFinding(JsonNode finding, int line, String rule) {
        assertEquals(rule, finding.get("rule").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String language, SourceClass kind) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Files.writeString(
            run.workingDirectory().resolve(INCLUDED), new SourceNotation(language).fields(
                new SourceNotation(language).citation(text(language, kind))
            )
        );
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the source fields");
        return run;
    }

    private static String text(String language, SourceClass kind) {
        BuiltInDefaults defaults = new BuiltInDefaults();
        String title = "pl".equals(language) ? "Notatki" : "Notes";
        String claim = "pl".equals(language) ? "Brama jest otwarta." : BYTES;
        return "= %s%n%s%n%n%s%n%n%sfootnote:gate[<<record>>, line 1: \"+%s+\".]%n%n"
            .formatted(
                title, fragment(defaults, "header") + "\n:lang: " + language, fragment(defaults, "htmlPreamble"), claim,
                BYTES
            )
            + about(language) + "\n\n[[sources]]\n== " + ("pl".equals(language) ? "Źródła" : "Sources") + "\n\n"
            + ". [[record,Record]]_Record_\n[horizontal.source-fields]\nTitle:: Record\n"
            + (kind == SourceClass.REQUEST ? "" : "Type:: Other\nDescription:: Paper index of records\n")
            + "Status:: unknown\n" + fields(language, kind) + "\n" + fragment(defaults, "htmlFooter") + "\n";
    }

    private static String fields(String language, SourceClass kind) {
        String date = date(language);
        return switch (kind) {
            case ARCHIVED_FILE -> "Archived as:: `" + ARCHIVE + "`\nSHA-256:: `+" + DIGEST + "+`\n";
            case WEB_SOURCE -> "URL:: https://example.invalid/record\nAccessed:: " + date + "\nAccess:: subscription\n";
            case REQUEST -> "Request of:: " + date + "\nBy:: email\n";
            case NOT_ARCHIVABLE -> "Not archived:: paper copy\n";
            case UNCLASSIFIED -> throw new IllegalArgumentException("A source-field control needs one class");
        };
    }

    private static String date(String language) {
        return "pl".equals(language) ? "20 września 2026 r." : "20 September 2026";
    }

    private static String key(SourceClass kind) {
        return switch (kind) {
            case ARCHIVED_FILE -> "Description";
            case WEB_SOURCE -> "Access";
            case REQUEST -> "By";
            case NOT_ARCHIVABLE -> "Not archived";
            case UNCLASSIFIED -> throw new IllegalArgumentException("A source-field control needs one class");
        };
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
