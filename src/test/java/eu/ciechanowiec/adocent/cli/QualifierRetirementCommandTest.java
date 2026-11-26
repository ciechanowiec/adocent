package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class QualifierRetirementCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final Pattern WRAPPED = Pattern.compile("[^\n]\n[^\n]");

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
        assertEquals(List.of(), CitationFormCommandTest.findings(prepared(root, ENGLISH, sentence), ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = "The grant includes an added bonus beyond the usual bonus.|Prose.TooWordy|added bonus"
    )
    void retainsSeparatelyScopedWordingChecks(String sentence, String rule, String token, @TempDir Path root) {
        List<JsonNode> findings = CitationFormCommandTest.findings(prepared(root, ENGLISH, sentence), ENGLISH);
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
        CommandRun run = prepared(root, language, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(control, mutation));
        configured(run, language, mutation);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, language);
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
        configured(run, language, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Weasel", "Hedging", "Marketing", "RedundantQualifiers"})
    void rejectsObsoleteConfigurationKeys(String name, @TempDir Path root) {
        CommandRun run = prepared(root, ENGLISH, "The gate is open.");
        run.configured("rules:\n  Prose." + name + ": off\n");
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Weasel", "Hedging", "Marketing", "RedundantQualifiers"})
    @SneakyThrows
    void rejectsObsoleteSuppressionReferences(String name, @TempDir Path root) {
        String sentence = "The gate is open.";
        CommandRun run = prepared(root, ENGLISH, sentence);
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
    static CommandRun prepared(Path root, String language, String sentence) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        String previous = "pl".equals(language) ? "Ten opis dotyczy bramy." : "The note describes the gate.";
        Path input = root.resolve(INCLUDED);
        Files.writeString(input, Files.readString(input).replace(previous, sentence));
        configured(run, language, sentence);
        return run;
    }

    /*
     * A sentence written over two source lines tests how another rule reads across the break, so the
     * rule that reports the break itself is turned off for it.
     */
    static void configured(CommandRun run, String language, String sentence) {
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        String rules = WRAPPED.matcher(sentence).find() ? "rules:\n  Markup.ParagraphLineBreak: off\n" : "rules: {}\n";
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + rules);
    }
}
