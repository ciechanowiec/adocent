package eu.ciechanowiec.adocent.cli.lint;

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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class QualifierRetirementCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The two integers are relatively prime.",
            "The blade has a sharp cutting edge.",
            "The count can be more or less than ten.",
            "The archive holds past plans and future plans.",
            "The sensor has a dynamic range of ten volts.",
            "The tank is completely filled with water.",
            "The coin is bent. It's probable that the coin will land on its marked face.",
            "The town in which we live in fear needs help."
        }
    )
    void preservesTechnicalMeaningBoundsAndPhraseAttachment(String sentence, @TempDir Path root) {
        assertEquals(List.of(), LintAnswer.findings(SentenceProject.prepared(root, ENGLISH, sentence), ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = "The grant includes an added bonus beyond the usual bonus.|Prose.TooWordy|added bonus"
    )
    void retainsSeparatelyScopedWordingChecks(String sentence, String rule, String token, @TempDir Path root) {
        List<JsonNode> findings = LintAnswer.findings(SentenceProject.prepared(root, ENGLISH, sentence), ENGLISH);
        assertEquals(List.of(rule), findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(sentence.indexOf(token) + 1, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesIndependentSpellingErrorsAndRestoresThePermission(String language, @TempDir Path root) {
        String control = "pl".equals(language) ? "Rura nie ma spoiny." : "The two integers are relatively prime.";
        String mutation = "pl".equals(language) ? "Kaucjaa zabezpiecza zwrot klucza."
            : "The e-mail address is current.";
        CommandRun run = SentenceProject.prepared(root, language, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(control, mutation));
        SentenceProject.configured(run, language, mutation);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        String rule = "pl".equals(language) ? "LanguageTool.MORFOLOGIK_RULE_PL_PL" : "Terminology.WordList";
        assertEquals(List.of(rule), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !line.equals(control)).count() + 1, finding.get("line").asLong()
        );
        assertEquals("pl".equals(language) ? 1 : mutation.indexOf("e-mail") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        Files.writeString(input, original);
        SentenceProject.configured(run, language, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Weasel", "Hedging", "Marketing", "RedundantQualifiers"})
    void rejectsObsoleteConfigurationKeys(String name, @TempDir Path root) {
        CommandRun run = SentenceProject.prepared(root, ENGLISH, "The gate is open.");
        run.configured("rules:\n  Prose." + name + ": off\n");
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Weasel", "Hedging", "Marketing", "RedundantQualifiers"})
    void rejectsObsoleteSuppressionReferences(String name, @TempDir Path root) {
        Outcome outcome = SentenceProject.suppressedLint(root, "Prose." + name);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }
}
