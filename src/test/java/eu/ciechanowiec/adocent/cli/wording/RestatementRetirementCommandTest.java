package eu.ciechanowiec.adocent.cli.wording;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class RestatementRetirementCommandTest {

    private static final String OPENING = """
        [abstract]
        == Abstract

        The cache is cleared whenever a record of the table changes.

        == Gate Status

        """;

    private static final String SECTIONS = """
        == Cache Behavior

        . The cache is cleared whenever a record of the table changes.
        . The cache stores report data. It holds no personal data.

        """;

    private static final String CLAIM = "The gate is open.footnote:";

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The cache is cleared after ten minutes of inactivity. "
                + "The cache is cleared after twenty minutes of inactivity.",
            "The cache is cleared whenever a record of the table changes. "
                + "The cache is cleared whenever a record of the table changes during maintenance.",
            "Two successive test cycles produced these observations. The guard opens the gate and checks the lock. "
                + "The guard opens the gate and checks the lock.",
            "The cache is cleared. The cache is cleared."
        }
    )
    @SneakyThrows
    void doesNotInferRedundantAssertionsFromSimilarOrIdenticalSentences(String body, @TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, body);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void permitsTheDevelopedAbstractAndPreservesAnIndependentWordError(@TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, ENGLISH);
        Path file = root.resolve(INCLUDED);
        String original = Files.readString(file);
        Files.writeString(file, developed(original));
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Files.writeString(file, original.replace("The note describes the gate.", "The gate is is open."));
        run.configured("document:\n  about: |-\n    == About the Document\n\n    The gate is is open.\nrules: {}\n");
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertTrue(
            findings.stream().anyMatch(finding -> "Prose.Repetition".equals(finding.get("rule").asString())), findings
                .toString()
        );
    }

    @Test
    @SneakyThrows
    void permitsDistinctPolishRelationshipsAndKeepsImmediateRepetition(@TempDir Path root) {
        CommandRun permitted = prepared(root, "pl", "Cena dostawy nie zależy od ceny towaru.");
        assertEquals(List.of(), LintAnswer.findings(permitted, "pl"));
        Path file = root.resolve(INCLUDED);
        Files.writeString(
            file, Files.readString(file).replace("Cena dostawy nie zależy od ceny towaru.", "Brama jest jest otwarta.")
        );
        permitted.configured(
            "document:\n  about: |-\n    == Opis dokumentu\n\n    Brama jest jest otwarta.\nrules: {}\n"
        );
        List<JsonNode> findings = LintAnswer.findings(permitted, "pl");
        assertTrue(
            findings.stream().anyMatch(finding -> "Prose.Repetition".equals(finding.get("rule").asString())), findings
                .toString()
        );
    }

    @Test
    void rejectsAnObsoleteConfiguredRuleInsteadOfKeepingANoOp(@TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, "The note describes the gate.");
        run.configured("rules:\n  Prose.Restatement: off\n");
        Outcome outcome = run.perform("lint", "documents/notes.en.adoc");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose.Restatement"), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void rejectsAnObsoleteSuppressionReference(@TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, "The note describes the gate.");
        Path file = root.resolve(INCLUDED);
        Files.writeString(
            file, Files.readString(file).replace(
                "The note describes the gate.",
                "// adocent-disable-next-line Prose.Restatement\nThe note describes the gate."
            )
        );
        Outcome outcome = run.perform("lint", "documents/notes.en.adoc");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose.Restatement"), outcome.diagnostics());
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String language, String body) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String previous = "pl".equals(language) ? "Ten opis dotyczy bramy." : "The note describes the gate.";
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        Path file = root.resolve(INCLUDED);
        Files.writeString(file, Files.readString(file).replace(previous, body));
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + body).indent(4) + "rules: {}\n");
        return run;
    }

    private static String developed(String original) {
        String developed = original.replace(CLAIM, OPENING + CLAIM)
            .replace("== About the Document", SECTIONS + "== About the Document");
        assertTrue(developed.contains(OPENING + CLAIM), developed);
        assertTrue(developed.contains(SECTIONS + "== About the Document"), developed);
        return developed;
    }
}
