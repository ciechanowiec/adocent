package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class AuthorInvolvementCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "We collected the samples ourselves.",
            "The team collected the samples.",
            "I collected the samples myself.",
            "The technician collected the samples.",
            "The witness saw the collision.",
            "You must sign the form.",
            "Sign the form."
        }
    )
    void preservesMaterialInvolvementAndDirectInstructions(String sentence, @TempDir Path root) {
        assertEquals(
            List.of(), LintAnswer.findings(
                SentenceProject.prepared(root, ENGLISH, sentence), ENGLISH
            )
        );
    }

    @Test
    void doesNotInferInvolvementRelevanceFromAnOpinionPronoun(@TempDir Path root) {
        assertEquals(
            List.of(), LintAnswer.findings(
                SentenceProject.prepared(root, ENGLISH, "I think the gate is open."), ENGLISH
            )
        );
    }

    @Test
    @SneakyThrows
    void retainsIndependentAgreementAndRestoresMaterialInvolvement(@TempDir Path root) {
        String control = "We collected the samples ourselves.";
        String mutation = "We collects the samples ourselves.";
        CommandRun run = SentenceProject.prepared(root, ENGLISH, control);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(control, mutation));
        SentenceProject.configured(run, ENGLISH, mutation);
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertEquals(
            List.of("LanguageTool.NON3PRS_VERB"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(EnglishDescription.line(root, mutation), finding.get("line").asLong());
        assertEquals(mutation.indexOf("collects") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        Files.writeString(input, original);
        SentenceProject.configured(run, ENGLISH, control);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    @Test
    void retainsTheSeparatelyScopedWitnessWordingFinding(@TempDir Path root) {
        String sentence = "I witnessed the collision.";
        List<JsonNode> findings = LintAnswer.findings(
            SentenceProject.prepared(root, ENGLISH, sentence), ENGLISH
        );
        assertEquals(List.of("Prose.TooWordy"), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(EnglishDescription.line(root, sentence), finding.get("line").asLong());
        assertEquals(sentence.indexOf("witnessed") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals("Wordy phrase 'witnessed', which a shorter equivalent states", finding.get("message").asString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"FirstPerson", "FirstPersonPlural"})
    void rejectsObsoleteConfigurationKeys(String name, @TempDir Path root) {
        CommandRun run = SentenceProject.prepared(root, ENGLISH, "The gate is open.");
        run.configured("rules:\n  Prose." + name + ": off\n");
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"FirstPerson", "FirstPersonPlural"})
    void rejectsObsoleteSuppressionReferences(String name, @TempDir Path root) {
        Outcome outcome = SentenceProject.suppressedLint(root, "Prose." + name);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }
}
