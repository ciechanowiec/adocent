package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class LiteralMeaningCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String CLICHES_RULE = "Prose.Cliches";

    private static final String JARGON = "The team picks the low-hanging fruit by fixing the smallest defects first.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The algorithm uses divide and conquer. It splits the input, solves each smaller part, "
                + "and combines the results.",
            "The report supports drill-down from yearly totals to monthly values.",
            "The divers inspected the hull.",
            "The operation will decimate the signal by a factor of four after filtering.",
            "The clerk checked the visitor's bona fides by checking the passport.",
            "The pool is deceptively shallow. It looks deep, but it's only one meter deep.",
            "The effete organism can no longer reproduce.",
            "The review condemns the fulsome praise as excessive and insincere.",
            "The child waited hopefully for a reply, expecting good news.",
            "The child nodded thankfully to express gratitude for the gift.",
            "The algorithm splits the input, solves each smaller part, and combines the results.",
            "The report can show monthly values below each yearly total.",
            "The diver inspected the hull.",
            "The set consists of the numbers one and two.",
            "The speaker was passionate, showing strong emotion throughout the speech."
        }
    )
    void preservesLiteralAndExplicitlyDisambiguatedSenses(String sentence, @TempDir Path root) {
        assertEquals(List.of(), CitationFormCommandTest.findings(prepared(root, sentence), ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The set is comprised of the numbers one and two.|LanguageTool.COMPRISED_OF|9",
            "The pool is deceptively shallow. It looks deep, but it is only one meter deep.|English.Contractions|53",
            "The speaker was impassionate, showing strong emotion throughout the speech."
                + "|LanguageTool.MORFOLOGIK_RULE_EN_US|17"
        }
    )
    @SneakyThrows
    void retainsIndependentFindingsWithoutInferringAmbiguity(
        String sentence, String rule, int column, @TempDir Path root
    ) {
        List<JsonNode> findings = CitationFormCommandTest.findings(prepared(root, sentence), ENGLISH);
        assertEquals(List.of(rule), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line(root, sentence), finding.get("line").asLong());
        assertEquals(column, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The team must repeat every step.|The failed migration puts the team back to square one. "
                + "The team must repeat every step.|" + CLICHES_RULE,
            "The team fixes the smallest defects first.|" + JARGON + "|Prose.Jargon",
            "The report is enclosed.|Enclosed please find the report.|Prose.Archaisms"
        }
    )
    @SneakyThrows
    void retainsTheFigurativeOrStiltedErrorAndRestoresThePlainStatement(
        String permitted, String forbidden, String rule, @TempDir Path root
    ) {
        CommandRun run = prepared(root, permitted);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(permitted, forbidden));
        configured(run, forbidden);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(List.of(rule), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line(root, forbidden), finding.get("line").asLong());
        assertEquals(forbidden.indexOf(wording(rule)) + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        Files.writeString(input, original);
        configured(run, permitted);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void preservesRetainedTokensInCodeNamesAndAnArchivedQuotation(@TempDir Path root) {
        String text = """
            . The `enclosed please find` phrase occurs in the report.
            . The Back to Square One Club met.
            . The team fixes the smallest defects first.""";
        CommandRun run = prepared(root, text);
        Path input = root.resolve(INCLUDED);
        String original = archivedQuotation(root);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        String forbidden = text.replace("The team fixes the smallest defects first.", JARGON);
        Files.writeString(input, original.replace(text, forbidden));
        configured(run, forbidden);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(List.of("Prose.Jargon"), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line(root, ". " + JARGON), finding.get("line").asLong());
        assertEquals((". " + JARGON).indexOf("low-hanging fruit") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        Files.writeString(input, original);
        configured(run, text);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @Test
    void rejectsTheRetiredConfigurationKey(@TempDir Path root) {
        CommandRun run = prepared(root, "The gate is open.");
        run.configured("rules:\n  Prose.Skunked: off\n");
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose.Skunked"), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void rejectsTheRetiredSuppressionReference(@TempDir Path root) {
        String sentence = "The gate is open.";
        CommandRun run = prepared(root, sentence);
        Path input = root.resolve(INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(
                sentence, "// adocent-disable-next-line Prose.Skunked\n" + sentence
            )
        );
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose.Skunked"), outcome.diagnostics());
    }

    @SneakyThrows
    private static String archivedQuotation(Path root) {
        String digest = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(JARGON.getBytes(StandardCharsets.UTF_8))
        );
        Path input = root.resolve(INCLUDED);
        String text = Files.readString(input).replace("\"+The gate is open.+\"", "\"+" + JARGON + "+\"")
            .replaceFirst("SHA-256::.*", "SHA-256:: `+" + digest + "+`");
        Files.writeString(root.resolve(".adocent/resources/sources/record.txt"), JARGON);
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\nBack to Square One Club\n");
        Files.writeString(input, text);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record retained jargon quotation");
        return text;
    }

    private static String wording(String rule) {
        if (CLICHES_RULE.equals(rule)) {
            return "back to square one";
        }
        return "Prose.Jargon".equals(rule) ? "low-hanging fruit" : "Enclosed please find";
    }

    @SneakyThrows
    private static long line(Path root, String sentence) {
        return Files.readString(root.resolve(INCLUDED)).lines().takeWhile(value -> !value.equals(sentence)).count() + 1;
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String sentence) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, ENGLISH);
        Path input = root.resolve(INCLUDED);
        Files.writeString(input, Files.readString(input).replace("The note describes the gate.", sentence));
        configured(run, sentence);
        return run;
    }

    private static void configured(CommandRun run, String sentence) {
        run.configured("document:\n  about: |-\n" + ("== About the Document\n\n" + sentence).indent(4) + "rules: {}\n");
    }
}
