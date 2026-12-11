package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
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

class DraftEvidenceCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String ENGLISH = "en";

    private static final String RETIRED = "Source.DraftPinned";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The text proposes a payment term.",
            "en|The draft proposes a payment term.",
            "en|The parties agreed to the payment term.",
            "en|The parties agreed to the draft payment term.",
            "pl|Tekst proponuje termin płatności.",
            "pl|Wersja robocza proponuje termin płatności.",
            "pl|Strony uzgodniły termin płatności.",
            "pl|Strony uzgodniły termin płatności ze szkicu."
        }
    )
    void neverSubstitutesAcknowledgementForTheUnclassifiedSupportVerdict(
        String language, String claim, @TempDir Path root
    ) {
        String quote = proposed(language);
        assertEquals(List.of(), findings(prepared(root, language, claim + citation(language, quote), quote), language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void preservesEachReuseOccurrenceAndItsOwnUnclassifiedClaim(String language, @TempDir Path root) {
        String quote = proposed(language);
        String acknowledged = ENGLISH.equals(language) ? "The draft proposes a payment term."
            : "Wersja robocza proponuje termin płatności.";
        String settled = ENGLISH.equals(language) ? "The parties agreed to the payment term."
            : "Strony uzgodniły termin płatności.";
        String body = ". " + acknowledged + citation(language, quote) + "\n\n. " + settled + "footnote:evidence[]";
        CommandRun run = prepared(root, language, body, quote);
        assertEquals(List.of(), findings(run, language));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(root.resolve(ArchivedSourceProject.document(language))),
            ENGLISH.equals(language) ? Language.ENGLISH : Language.POLISH
        ).parsed();
        List<CitedFootnote> citations = new CitationReading(document).footnotes();
        assertEquals(2, citations.size());
        assertTrue(citations.getFirst().citation());
        assertTrue(citations.getLast().reuse());
        assertTrue(citations.getLast().start() > citations.getFirst().start());
        assertTrue(citations.getLast().claim().contains(settled));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void preservesSupportedAssumedFutureStandingWithoutInferringCurrentFinality(String language, @TempDir Path root) {
        boolean english = ENGLISH.equals(language);
        String quote = english ? "After approval, the proposal will have final status."
            : "Po zatwierdzeniu propozycja będzie mieć status końcowy.";
        String premise = english ? "The next statement assumes that the agreement has been approved."
            : "Następne zdanie zakłada, że umowa została zatwierdzona.";
        String claim = english ? "The source xref:#record[Draft Proposal] has final status."
            : "Źródło xref:#record[Szkic propozycji] ma status końcowy.";
        String body = ". " + premise + "\n\n. " + claim + citation(language, quote);
        assertEquals(List.of(), findings(prepared(root, language, body, quote), language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesIndependentQuoteAndDigestErrorsThenRestoresTheProposal(String language, @TempDir Path root) {
        String quote = proposed(language);
        CommandRun run = prepared(root, language, quote + citation(language, quote), quote);
        assertEquals(List.of(), findings(run, language));
        String original = Files.readString(root.resolve(INCLUDED));
        String changed = ENGLISH.equals(language) ? quote.replace("payment", "delivery")
            : quote.replace("płatności", "dostawy");
        run.document(INCLUDED, original.replace("\"+" + quote + "+\"", "\"+" + changed + "+\""));
        String line = original.lines().filter(value -> value.contains("footnote:evidence[")).findFirst().orElseThrow();
        JsonNode missing = finding(
            findings(run, language), "Source.QuoteFound", number(original, "footnote:evidence["),
            line.indexOf("<<record>>") + 1
        );
        assertEquals(
            new SourceNotation(language).said(SourceMessage.QUOTE_MISSING, ARCHIVE), missing.get("message").asString()
        );
        String actual = digest(quote.getBytes(StandardCharsets.UTF_8));
        String wrong = (actual.startsWith("0") ? "1" : "0") + actual.substring(1);
        run.document(INCLUDED, original.replace(actual, wrong));
        JsonNode mismatch = finding(findings(run, language), "Source.DigestMatches", number(original, "SHA-256::"), 1);
        assertEquals(
            new SourceNotation(language).said(SourceMessage.DIGEST_MISMATCH, wrong, actual),
            mismatch.get("message").asString()
        );
        run.document(INCLUDED, original);
        assertEquals(List.of(), findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesTheCompleteBlankStatusFindingsAndRestoresTheField(String language, @TempDir Path root) {
        String quote = proposed(language);
        CommandRun run = prepared(root, language, quote + citation(language, quote), quote);
        String original = Files.readString(root.resolve(INCLUDED));
        assertEquals(List.of(), findings(run, language));
        run.document(INCLUDED, original.replace(new SourceNotation(language).fields("Status:: draft"), "Status::"));
        List<JsonNode> found = findings(run, language);
        assertEquals(
            List.of("Citation.BibliographyFormat", "Source.FieldSchema", "Citation.BibliographyFormat"),
            found.stream().map(row -> row.get("rule").asString()).toList()
        );
        int status = number(original, "Status::");
        assertEquals(List.of(status, status, status + 1), found.stream().map(row -> row.get("line").asInt()).toList());
        assertEquals(
            new SourceNotation(language).said(
                SourceSchemaMessage.FIELD_BLANK, new SourceNotation(language).field("Status")
            ),
            found.get(1).get("message").asString()
        );
        for (JsonNode row : found) {
            assertEquals(INCLUDED, row.get("path").asString());
            assertEquals(1, row.get("column").asInt());
            assertEquals("error", row.get("severity").asString());
        }
        run.document(INCLUDED, original);
        assertEquals(List.of(), findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void keepsArchiveCommitStandingDistinctFromTheDraftSourcesStanding(String language, @TempDir Path root) {
        String quote = proposed(language);
        CommandRun run = prepared(root, language, quote + citation(language, quote), quote);
        assertEquals(List.of(), findings(run, language));
        String original = Files.readString(root.resolve(INCLUDED));
        int line = number(original, new SourceNotation(language).field("Archived as") + "::");
        GitCommand git = new GitCommand(root);
        git.said("rm", "--cached", "--", ARCHIVE);
        git.said("commit", "-q", "-m", "Leave archive uncommitted");
        assertEquals(
            new SourceNotation(language).said(SourceMessage.UNPINNED, ARCHIVE), finding(
                findings(run, language), "Source.GitPinned", line, 1
            ).get("message").asString()
        );
        git.said("add", "--", ARCHIVE);
        run.document(INCLUDED, original + "\n");
        List<JsonNode> warning = findings(run, language);
        assertEquals(1, warning.size());
        JsonNode warningFinding = warning.getFirst();
        assertEquals("Source.GitPinnedDraft", warningFinding.get("rule").asString());
        assertEquals("warning", warningFinding.get("severity").asString());
        assertEquals(INCLUDED, warningFinding.get("path").asString());
        assertEquals(line, warningFinding.get("line").asInt());
        assertEquals(1, warningFinding.get("column").asInt());
        assertEquals(
            new SourceNotation(language).said(SourceMessage.UNPINNED, ARCHIVE), warningFinding.get("message").asString()
        );
        git.said("add", "--", INCLUDED);
        git.said("commit", "-q", "-m", "Record document and archive");
        assertEquals(List.of(), findings(run, language));
    }

    @Test
    void rejectsTheRetiredConfigurationIdentity(@TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, ENGLISH);
        run.configured("rules:\n  " + RETIRED + ": off\n");
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(RETIRED), outcome.diagnostics());
    }

    @Test
    void rejectsTheRetiredSuppressionIdentity(@TempDir Path root) {
        CommandRun run = SentenceProject.prepared(
            root, ENGLISH, "// adocent-disable-next-line " + RETIRED + "\nThe gate is open."
        );
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(RETIRED), outcome.diagnostics());
    }

    @SneakyThrows
    private static CommandRun prepared(Path root, String language, String body, String quote) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path archive = root.resolve(ARCHIVE);
        String previous = digest(Files.readAllBytes(archive));
        Files.writeString(archive, quote);
        String original = Files.readString(root.resolve(INCLUDED));
        String opening = original.lines().filter(line -> line.contains("footnote:gate[")).findFirst().orElseThrow();
        run.document(
            INCLUDED, original.replace(opening, body)
                .replace(
                    new SourceNotation(language).fields("Type:: Report\n"),
                    new SourceNotation(language).fields("Type:: Contract\nParties:: Buyer and seller\nStatus:: draft\n")
                ).replace(previous, digest(quote.getBytes(StandardCharsets.UTF_8)))
        );
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the draft evidence");
        return run;
    }

    private static String proposed(String language) {
        return ENGLISH.equals(language) ? "The text proposes a payment term." : "Tekst proponuje termin płatności.";
    }

    private static String citation(String language, String quote) {
        return "footnote:evidence[<<record>>, " + new SourceNotation(language).line() + " 1: \"+" + quote + "+\".]";
    }

    @SneakyThrows
    private static String digest(byte[] bytes) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static int number(String source, String token) {
        return Math.toIntExact(source.lines().takeWhile(line -> !line.contains(token)).count() + 1);
    }

    private static JsonNode finding(List<JsonNode> findings, String rule, int line, int column) {
        assertEquals(1, findings.size());
        JsonNode found = findings.getFirst();
        assertEquals(rule, found.get("rule").asString());
        assertEquals(INCLUDED, found.get("path").asString());
        assertEquals(line, found.get("line").asInt());
        assertEquals(column, found.get("column").asInt());
        assertEquals("error", found.get("severity").asString());
        return found;
    }

    private static List<JsonNode> findings(CommandRun run, String language) {
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(language), "--json");
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
        List<JsonNode> findings = LintAnswer.findings(outcome.output()).valueStream()
            .toList();
        boolean errors = findings.stream().anyMatch(row -> "error".equals(row.get("severity").asString()));
        assertEquals(errors ? ExitCode.ERROR_FINDINGS : ExitCode.COMPLETED, outcome.code(), outcome.output());
        return findings;
    }
}
