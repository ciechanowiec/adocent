package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Default verdicts preserve included bibliography positions in English and Polish.
 */
class BibliographyCommandTest {

    private static final String RECOVERED_VARIANT = "recovered_variant";

    private static final String FIRST_LINE = "1:1:error";

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    private static final String SECTION = "bibliography/sources.adoc";

    private static final String SECOND = "bibliography/second.adoc";

    private static final String CLAIM = "The gate is open.";

    private static final String ENTRY = """
        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Title:: Record
        Status:: unknown
        Request of:: 20 September 2026
        By:: email
        """;

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            en, next
            pl, next
            en, wrap
            pl, wrap
            en, shared
            pl, shared
            en, blank
            pl, blank
            en, literal
            pl, literal
            en, joined
            pl, joined
            en, conditional_active
            pl, conditional_active
            en, conditional_inactive
            pl, conditional_inactive
            en, conditional_blank
            pl, conditional_blank
            """
    )
    @SneakyThrows
    void checksNativeFieldLinesAndRestoresTheCompleteDefaultVerdict(
        String language, String mutation, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language);
        String document = "notes.%s.adoc".formatted(language);
        Outcome control = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        Path first = root.resolve("bibliography/first.adoc");
        String original = Files.readString(first);
        Files.writeString(
            first, new SourceNotation(language).fields(
                fieldMutation(new SourceNotation("en").fields(original), mutation)
            )
        );
        Outcome changed = run.perform(LINT, document, JSON);
        List<String> expected = fieldFindings(mutation);
        assertEquals(
            expected.isEmpty() ? ExitCode.COMPLETED : ExitCode.ERROR_FINDINGS,
            changed.code(), changed.output() + changed.diagnostics()
        );
        JsonNode findings = LintAnswer.findings(changed.output());
        assertEquals(
            expected, StreamSupport.stream(findings.spliterator(), false)
                .map(BibliographyCommandTest::identity).sorted().toList(), changed.output()
        );
        Files.writeString(first, original);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            en, declaration
            pl, declaration
            en, header
            pl, header
            en, separated
            pl, separated
            en, variant
            pl, variant
            en, outside
            pl, outside
            en, recovered_variant
            pl, recovered_variant
            en, first_detached
            pl, first_detached
            """
    )
    @SneakyThrows
    void discoversExplicitRecordsAndRestoresTheCompleteDefaultVerdict(
        String language, String mutation, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language);
        String document = "notes.%s.adoc".formatted(language);
        Outcome control = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        String path = Map.of(
            "outside", SECTION, RECOVERED_VARIANT, SECTION,
            "first_detached", "bibliography/first.adoc"
        ).getOrDefault(mutation, SECOND);
        Path changed = root.resolve(path);
        String original = Files.readString(changed);
        if (RECOVERED_VARIANT.equals(mutation)) {
            discoveryRoles(root, "[horizontal.source-fields]", "[horizontal,role=source-fields]");
        }
        Files.writeString(changed, discoveryMutation(original, mutation));
        Outcome rejected = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        assertEquals(
            discoveryFindings(mutation, language), StreamSupport.stream(findings.spliterator(), false)
                .map(BibliographyCommandTest::identity).sorted().toList(), rejected.output()
        );
        Files.writeString(changed, original);
        if (RECOVERED_VARIANT.equals(mutation)) {
            discoveryRoles(root, "[horizontal,role=source-fields]", "[horizontal.source-fields]");
        }
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    @SneakyThrows
    private static void discoveryRoles(Path root, CharSequence previous, CharSequence replacement) {
        for (String name : List.of("bibliography/first.adoc", SECOND)) {
            Path path = root.resolve(name);
            Files.writeString(path, Files.readString(path).replace(previous, replacement));
        }
    }

    private static String discoveryMutation(String original, String mutation) {
        Map<String, String> changed = Map.of(
            "declaration", original.replace("[[copy,Copy]]", ""),
            "header", original.replace(". [[copy,Copy]]_Copy_\n", ""),
            "separated", original.replace("[horizontal.source-fields]", "\n[horizontal.source-fields]"),
            "variant", original.replace("[horizontal.source-fields]", "[horizontal,role=source-fields]"),
            "outside", "include::second.adoc[]\n\n" + original.replace("include::second.adoc[]", ""),
            RECOVERED_VARIANT, original.replace("[[sources]]", ""),
            "first_detached", original.replace("[horizontal.source-fields]", "\n//\n\n[horizontal.source-fields]")
        );
        return Optional.ofNullable(changed.get(mutation)).orElseThrow();
    }

    private static List<String> discoveryFindings(String mutation, String language) {
        String structural = "Citation.BibliographyFormat:" + SECOND + ":";
        String written = text(language);
        String claim = written.lines().filter(line -> line.contains("<<copy>>")).findFirst().orElseThrow();
        long line = written.lines().takeWhile(found -> !found.equals(claim)).count() + 1;
        String citation = ":notes.%s.adoc:%d:%d:error".formatted(language, line, claim.indexOf("<<copy>>") + 1);
        Map<String, List<String>> expected = Map.of(
            "declaration", List.of(
                structural + FIRST_LINE, "Citation.ClosedSourceList" + citation,
                "Markup.InternalReferences" + citation, "Markup.XrefTargets" + citation
            ),
            "header", List.of(
                structural + "2:1:error", "Citation.ClosedSourceList" + citation,
                "Markup.InternalReferences" + citation, "Markup.XrefTargets" + citation
            ),
            "variant", List.of(structural + FIRST_LINE),
            "outside", List.of(structural + FIRST_LINE),
            RECOVERED_VARIANT, List.of(
                "Citation.BibliographyFormat:" + SECTION + ":2:1:error",
                "Citation.BibliographyFormat:bibliography/first.adoc:1:1:error", structural + FIRST_LINE
            ),
            "first_detached", List.of(
                "Citation.BibliographyFormat:bibliography/first.adoc:1:1:error",
                "Citation.BibliographyFormat:bibliography/first.adoc:1:1:error",
                "Citation.BibliographyFormat:bibliography/first.adoc:6:1:error",
                "Citation.BibliographyFormat:bibliography/first.adoc:9:1:error",
                structural + FIRST_LINE, structural + "3:1:error",
                "Source.ClassSchema:bibliography/first.adoc:1:1:error", "Source.ClassSchema:" + SECOND + ":1:1:error",
                "Source.TypeSchema:bibliography/first.adoc:1:1:error", "Source.TypeSchema:" + SECOND + ":1:1:error"
            ),
            "separated", List.of(
                structural + FIRST_LINE, structural + FIRST_LINE, structural + "4:1:error",
                "Source.ClassSchema:" + SECOND + ":1:1:error", "Source.TypeSchema:" + SECOND + ":1:1:error"
            )
        );
        return Optional.ofNullable(expected.get(mutation)).orElseThrow().stream().sorted().toList();
    }

    private static String fieldMutation(String original, String mutation) {
        Map<String, String> changed = Map.of(
            "next", original.replace("Title:: Record", "Title::\nRecord"),
            "wrap", original.replace("Title:: Record", "Title:: Record\ncontinued title"),
            "shared", original.replace("Title:: Record", "Title::"),
            "blank", original.replace("By:: email", "By::"),
            "literal", original.replace("Title:: Record", "Title:: A Guide to Type:: Markers"),
            "joined", original.replace("\nBy:: email", " By:: email")
        );
        return Optional.ofNullable(changed.get(mutation)).orElseGet(() -> conditionalMutation(original, mutation));
    }

    private static String conditionalMutation(String original, String mutation) {
        Map<String, String> attributes = Map.of(
            "conditional_active", "backend-html5", "conditional_inactive", "unavailable", "conditional_blank",
            "unavailable"
        );
        String attribute = Optional.ofNullable(attributes.get(mutation)).orElseThrow();
        String changed = original.replace(
            "Status:: unknown", "ifdef::" + attribute + "[]\nStatus:: unknown\nendif::[]"
        );
        return "conditional_blank".equals(mutation) ? changed.replace("By:: email", "By::") : changed;
    }

    private static List<String> fieldFindings(String mutation) {
        String structural = "Citation.BibliographyFormat:bibliography/first.adoc:";
        Map<String, List<String>> expected = Map.of(
            "next", List.of(structural + "3:1:error"),
            "wrap", List.of(structural + "3:1:error"),
            "shared", List.of(
                structural + "3:1:error", structural + "4:1:error",
                "Source.TypeSchema:bibliography/first.adoc:3:1:error"
            ),
            "blank", List.of("Source.FieldSchema:bibliography/first.adoc:6:1:error"),
            "literal", List.of(),
            "conditional_active", List.of(),
            "conditional_inactive", List.of(),
            "conditional_blank", List.of("Source.FieldSchema:bibliography/first.adoc:1:1:error"),
            "joined", List.of(
                "Source.FieldSchema:bibliography/first.adoc:5:1:error",
                "Source.TypeSchema:bibliography/first.adoc:1:1:error"
            )
        );
        return Optional.ofNullable(expected.get(mutation)).orElseThrow();
    }

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            en, missing
            pl, missing
            en, uppercase
            pl, uppercase
            en, label
            pl, label
            en, broken
            pl, broken
            en, headless
            pl, headless
            en, absent
            pl, absent
            """
    )
    @SneakyThrows
    void recoversSourceRecordsAndRestoresTheCompleteDefaultVerdict(
        String language, String mutation, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language);
        String document = "notes.%s.adoc".formatted(language);
        Outcome control = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        Path section = root.resolve(SECTION);
        String original = Files.readString(section);
        Files.writeString(section, recovered(original, mutation));
        Outcome changed = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.ERROR_FINDINGS, changed.code(), changed.output() + changed.diagnostics());
        JsonNode findings = LintAnswer.findings(changed.output());
        assertEquals(
            expected(mutation), StreamSupport.stream(findings.spliterator(), false)
                .map(BibliographyCommandTest::identity).toList(), changed.output()
        );
        Files.writeString(section, original);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    private static String recovered(String original, String mutation) {
        return switch (mutation) {
            case "missing" -> original.replace("[[sources]]", "");
            case "uppercase" -> original.replace("[[sources]]", "[[Sources]]");
            case "label" -> original.replace("[[sources]]", "[[sources,]]");
            case "broken" -> original.replace("[[sources]]", "[[sources]");
            case "headless" -> original.replaceAll("== (?:Sources|Źródła)", "");
            case "absent" -> original.replace("[[sources]]", "").replaceAll("== (?:Sources|Źródła)", "");
            case null, default -> throw new IllegalArgumentException("Unknown bibliography mutation: " + mutation);
        };
    }

    private static List<String> expected(String mutation) {
        String bibliography = "Citation.BibliographyFormat:" + SECTION + ":";
        List<String> malformed = List.of(bibliography + FIRST_LINE, "Markup.AnchorFormat:" + SECTION + ":1:1:error");
        List<String> joined = Stream.concat(
            malformed.stream(), Stream.of("Markup.ParagraphLineBreak:" + SECTION + ":" + FIRST_LINE)
        ).toList();
        Map<String, List<String>> findings = Map.of(
            "missing", List.of(bibliography + "2:1:error"),
            "uppercase", malformed,
            "label", joined,
            "broken", joined,
            "headless", List.of(bibliography + FIRST_LINE),
            "absent", List.of("Citation.BibliographyFormat:bibliography/first.adoc:1:1:error")
        );
        return Optional.ofNullable(findings.get(mutation))
            .orElseThrow(() -> new IllegalArgumentException("Unknown bibliography mutation: " + mutation));
    }

    private static String identity(JsonNode finding) {
        return "%s:%s:%s:%s:%s".formatted(
            finding.get("rule").asString(), finding.get("path").asString(),
            finding.get("line").asInt(), finding.get("column").asInt(), finding.get("severity").asString()
        );
    }

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            en, blank
            pl, blank
            en, comment
            pl, comment
            en, duplicate
            pl, duplicate
            """
    )
    @SneakyThrows
    void changesOneBibliographyPropertyAndRestoresTheDefaultVerdict(
        String language, String mutation, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language);
        String document = "notes.%s.adoc".formatted(language);
        Outcome control = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        Path changed = root.resolve("duplicate".equals(mutation) ? SECOND : SECTION);
        String original = Files.readString(changed);
        Files.writeString(changed, mutated(original, mutation));
        Outcome rejected = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        assertEquals(1, findings.size(), rejected.output());
        assertFinding(findings.get(0), mutation, language);
        Files.writeString(changed, original);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    private static String mutated(String original, String mutation) {
        return switch (mutation) {
            case "blank" -> original.replace("[[sources]]\n", "[[sources]]\n\n");
            case "comment" -> original.replace("[[sources]]\n", "[[sources]]\n// A comment\n");
            case "duplicate" -> original.replace("copy,Copy", "copy,Record").replace("_Copy_", "_Record_");
            case null, default -> throw new IllegalArgumentException("Unknown bibliography mutation: " + mutation);
        };
    }

    private static void assertFinding(JsonNode finding, String mutation, String language) {
        assertEquals("Citation.BibliographyFormat", finding.get("rule").asString());
        assertEquals("duplicate".equals(mutation) ? SECOND : SECTION, finding.get("path").asString());
        assertEquals(1, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        Language written = "pl".equals(language) ? Language.POLISH : Language.ENGLISH;
        assertEquals(
            "duplicate".equals(mutation)
                ? WordingCatalog.carried().formatted(
                    CitationBibliographyMessage.REPEATED_LABEL, written, "Record", "bibliography/first.adoc", 1
                ) : WordingCatalog.carried().text(CitationBibliographyMessage.DETACHED_ANCHOR, written),
            finding.get("message").asString()
        );
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String language) {
        GitCommand git = new GitCommand(root);
        git.said("init", "-q");
        CommandRun run = new CommandRun(root).initialized();
        run.configured("document:\n  about: |-\n" + about(language).indent(4) + "rules: {}\n");
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\n");
        Files.createDirectories(root.resolve("bibliography"));
        String entry = new SourceNotation(language).fields(
            "pl".equals(language) ? ENTRY.replace("20 September 2026", "20 września 2026 r.") : ENTRY
        );
        Files.writeString(root.resolve("bibliography/first.adoc"), entry);
        Files.writeString(
            root.resolve(SECOND), entry.replace("record,Record", "copy,Copy").replace("_Record_", "_Copy_")
        );
        Files.writeString(
            root.resolve(SECTION), """
                [[sources]]
                == %s

                include::first.adoc[]

                include::second.adoc[]
                """.formatted("pl".equals(language) ? "Źródła" : "Sources")
        );
        run.document("notes.%s.adoc".formatted(language), text(language));
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the bibliography controls");
        return run;
    }

    private static String text(String language) {
        BuiltInDefaults defaults = new BuiltInDefaults();
        String title = "pl".equals(language) ? "Notatki" : "Notes";
        String claim = "pl".equals(language) ? "Brama jest otwarta." : CLAIM;
        String written
            = "= %s%n%s%n%n%s%n%n%sfootnote:gate[<<record>>, line 1: \"+%s+\"; <<copy>>, line 1: \"+%s+\".]%n%n"
                .formatted(
                    title, fragment(defaults, "header") + "\n:lang: " + language, fragment(defaults, "htmlPreamble"),
                    claim, CLAIM, CLAIM
                )
                + about(language) + "\n\ninclude::bibliography/sources.adoc[]\n\n" + fragment(defaults, "htmlFooter")
                + "\n";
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
