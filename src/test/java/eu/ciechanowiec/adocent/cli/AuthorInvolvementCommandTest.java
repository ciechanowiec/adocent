package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
            List.of(), CitationFormCommandTest.findings(
                QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
            )
        );
    }

    @Test
    void doesNotInferInvolvementRelevanceFromAnOpinionPronoun(@TempDir Path root) {
        assertEquals(
            List.of(), CitationFormCommandTest.findings(
                QualifierRetirementCommandTest.prepared(root, ENGLISH, "I think the gate is open."), ENGLISH
            )
        );
    }

    @Test
    @SneakyThrows
    void retainsIndependentAgreementAndRestoresMaterialInvolvement(@TempDir Path root) {
        String control = "We collected the samples ourselves.";
        String mutation = "We collects the samples ourselves.";
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(control, mutation));
        QualifierRetirementCommandTest.configured(run, ENGLISH, mutation);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(
            List.of("LanguageTool.NON3PRS_VERB"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line(root, mutation), finding.get("line").asLong());
        assertEquals(mutation.indexOf("collects") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        Files.writeString(input, original);
        QualifierRetirementCommandTest.configured(run, ENGLISH, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @Test
    void retainsTheSeparatelyScopedWitnessWordingFinding(@TempDir Path root) {
        String sentence = "I witnessed the collision.";
        List<JsonNode> findings = CitationFormCommandTest.findings(
            QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
        );
        assertEquals(List.of("Prose.TooWordy"), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line(root, sentence), finding.get("line").asLong());
        assertEquals(sentence.indexOf("witnessed") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals("Wordy phrase 'witnessed', which a shorter equivalent states", finding.get("message").asString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"FirstPerson", "FirstPersonPlural"})
    void rejectsObsoleteConfigurationKeys(String name, @TempDir Path root) {
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, "The gate is open.");
        run.configured("rules:\n  Prose." + name + ": off\n");
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"FirstPerson", "FirstPersonPlural"})
    @SneakyThrows
    void rejectsObsoleteSuppressionReferences(String name, @TempDir Path root) {
        String sentence = "The gate is open.";
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence);
        Path input = root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(
                sentence, "// adocent-disable-next-line Prose." + name + "\n" + sentence
            )
        );
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @SneakyThrows
    private static long line(Path root, String sentence) {
        return Files.readString(root.resolve(INCLUDED)).lines().takeWhile(value -> !value.equals(sentence)).count() + 1;
    }
}
