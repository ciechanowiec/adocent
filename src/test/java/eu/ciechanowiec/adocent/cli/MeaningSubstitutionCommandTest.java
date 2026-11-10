package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

class MeaningSubstitutionCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The alumnus left school without graduating.", "The alumni left school without graduating.",
            "The fireman feeds coal into the boiler and never fights fires.",
            "The serviceman is a sailor aboard a naval ship.",
            "The study compares each woman doctor with a male doctor.",
            "The study compares women with men. Each woman scientist belongs to the first group.",
            "The record lists adult men and girls under ten.", "An android is a robot shaped like a human.",
            "The injured rider is disabled.", "The two firewalls use the same rules.",
            "The Internet Protocol (IP) routes data. The static IP address is internal.",
            "The nurse placed the tablet under the patient's tongue.",
            "The names are in order to match the register.",
            "Restart the pump in order to drain the tank."
        }
    )
    void preservesTheMeaningWithoutInferringAnEquivalentReplacement(String sentence, @TempDir Path root) {
        assertEquals(List.of(), CitationFormCommandTest.findings(prepared(root, sentence), ENGLISH));
    }

    @Test
    @SneakyThrows
    void retainsTheGenericRoleCorrectionAndRestoresTheNeutralRole(@TempDir Path root) {
        String permitted = "The role is open to applicants of any gender. Each police officer must carry a badge.";
        String forbidden = permitted.replace("police officer", "policeman");
        CommandRun run = prepared(root, permitted);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(permitted, forbidden));
        configured(run, forbidden);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(List.of("Prose.GenderedTerms"), findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !line.equals(permitted)).count() + 1,
            findings.getFirst().get("line").asLong()
        );
        assertEquals(forbidden.indexOf("policeman") + 1, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
        Files.writeString(input, original);
        configured(run, permitted);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The email address is current.|The e-mail address is current.",
            "pl|Kaucja zabezpiecza zwrot klucza.|Kaucjaa zabezpiecza zwrot klucza."
        }
    )
    @SneakyThrows
    void retainsTheSpellingErrorAndRestoresTheSameDocument(
        String language, String permitted, String forbidden, @TempDir Path root
    ) {
        boolean english = ENGLISH.equals(language);
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = english ? "The note describes the gate." : "Ten opis dotyczy bramy.";
        String heading = english ? "== About the Document" : "== Opis dokumentu";
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + permitted).indent(4) + "rules: {}\n");
        Files.writeString(input, original.replace(previous, permitted));
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + forbidden).indent(4) + "rules: {}\n");
        Files.writeString(input, original.replace(previous, forbidden));
        List<JsonNode> findings = CitationFormCommandTest.findings(run, language);
        String rule = english ? "Terminology.WordList" : "LanguageTool.MORFOLOGIK_RULE_PL_PL";
        assertEquals(List.of(rule), findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !line.equals(previous)).count() + 1,
            findings.getFirst().get("line").asLong()
        );
        String token = english ? "e-mail" : "Kaucjaa";
        assertEquals(forbidden.indexOf(token) + 1, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + permitted).indent(4) + "rules: {}\n");
        Files.writeString(input, original.replace(previous, permitted));
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }

    @Test
    @SneakyThrows
    void preservesCodeNamesAndArchivedQuotationWhileRejectingAuthoredSpelling(@TempDir Path root) {
        String protectedText = """
            . The `e-mail` address is current.
            . The E-mail Club met.
            . The Policeman Club meets here.
            . The email address is current.""";
        CommandRun run = prepared(root, protectedText);
        Path input = root.resolve(INCLUDED);
        String original = archivedQuotation(root);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        String forbidden = protectedText.replace("The email address", "The e-mail address");
        Files.writeString(input, original.replace(protectedText, forbidden));
        configured(run, forbidden);
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(
            List.of("Terminology.WordList"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !". The email address is current.".equals(line)).count() + 1,
            findings.getFirst().get("line").asLong()
        );
        assertEquals(". The ".length() + 1, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
        Files.writeString(input, original);
        configured(run, protectedText);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The Big E-mail Club met.|true|9", "The _Big E-mail Club_ met.|true|10",
            "The __Big E-mail Club__ met.|true|11",
            "The big E-mail Club met.|false|9", "The Big E-mail group met.|false|9",
            "The E-mail address is current.|false|5", "The _Big_ E-mail Club met.|false|11",
            "The Big E-mail Clubs met.|false|9"
        }
    )
    @SneakyThrows
    void preservesOnlyTheExactCompleteName(
        String sentence, boolean accepted, int column, @TempDir Path root
    ) {
        CommandRun run = prepared(root, sentence);
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\nBig E-mail Club\nE-mail\n");
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(
            accepted ? List.of() : List.of("Terminology.WordList"),
            findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        if (!accepted) {
            assertEquals(INCLUDED, findings.getFirst().get("path").asString());
            assertEquals(
                Files.readString(root.resolve(INCLUDED)).lines().takeWhile(line -> !line.equals(sentence)).count() + 1,
                findings.getFirst().get("line").asLong()
            );
            assertEquals(column, findings.getFirst().get("column").asInt());
            assertEquals("error", findings.getFirst().get("severity").asString());
        }
    }

    @SneakyThrows
    private static String archivedQuotation(Path root) {
        String quote = "The e-mail address is current.";
        String digest = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(quote.getBytes(StandardCharsets.UTF_8))
        );
        Path input = root.resolve(INCLUDED);
        String text = Files.readString(input).replace("The gate is open.footnote:", "The address is current.footnote:")
            .replace("\"+The gate is open.+\"", "\"+" + quote + "+\"")
            .replaceFirst("SHA-256::.*", "SHA-256:: `+" + digest + "+`");
        Files.writeString(root.resolve(".adocent/resources/sources/record.txt"), quote);
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\nE-mail Club\nPoliceman Club\n");
        Files.writeString(input, text);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record protected spelling evidence");
        return text;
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
