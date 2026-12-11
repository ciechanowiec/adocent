package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class TransitionMeaningCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ANNOUNCEMENT = "In xref:#costs[this section], we will explain the costs.";

    private static final String INCLUDE = "include::announcement.adoc[]";

    private static final String NATIVE = """
        The document records costs.

        [[costs]]
        === Costs

        include::announcement.adoc[]

        [[risks]]
        === Risks

        include::announcement.adoc[]""";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The bridge is closed. So we must use the tunnel.",
            "The bridge is closed. We must use the tunnel.",
            ". The office opens on weekdays. But it closes on holidays.\n\n. The desk opens at 09:00.",
            ". The office opens on weekdays.\n\n. The office closes on holidays.",
            "The cashier counts the cash at the end of the day.",
            "The cashier counts the cash at closing time.",
            "The fee isn't refundable. In other\nwords, the office won't return the fee.",
            "The cashier counts the cash at the end\nof the day.",
            "The supervisor said it's worth noting that the sensor was replaced.",
            "The camera will show the sample as we will see it through the window.",
            "The amount remains as already stated in the signed agreement.",
            "The crack is visible, as can be seen from the photograph.",
            "The forecast predicts a loss, but in actuality the balance is positive.",
            "The two designs differ in appearance but agree in essence.",
            "The simulation predicts a loss, but in reality the balance is positive.",
            "Through the window, it can be seen that the tank is empty.",
            "The pipes hold lead. It has long been known that lead is toxic.",
            "The contract says it may, however, be noted that deposits are refundable.",
            "The examiner judged it a great question because it exposed the missing premise.",
            "The volunteer was happy to help the injured person.",
            "Let me walk you through the museum before we discuss the exits.",
            "Let us turn our attention to the alarm when it sounds.",
            "The patient said I hope this helps before taking the medicine.",
            "The terminal hides input. It's needless to say the password aloud when the terminal accepts typing."
        }
    )
    void preservesConnectionsTimingFactualReportsAndLiteralActions(String sentence, @TempDir Path root) {
        assertEquals(
            List.of(), CitationFormCommandTest.findings(
                QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"crucial", "essential", "necessary"})
    void preservesTheActualRecordingRequirementForEachRemovedAlternative(String adjective, @TempDir Path root) {
        String sentence = "The form shows a date. It's " + adjective
            + " to note that date before processing the claim.";
        assertEquals(
            List.of(), CitationFormCommandTest.findings(
                QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "In this section, we will explain the costs.",
            "In this section, we will now turn our attention to the important subject of venue costs.",
            "Let me walk you through the pool settings.",
            ". The hall has a quiet section beside the entrance.\n\n. In this section, we will explain the costs.",
            ". The project brief is a separate document.\n\n. In this document, we will explain the costs."
        }
    )
    void leavesAnnouncementRoleAndDeicticIdentityUnclassified(String sentence, @TempDir Path root) {
        assertEquals(
            List.of(), CitationFormCommandTest.findings(
                QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
            )
        );
    }

    /*
     * The retired filler rules left these phrases alone. Prose.EmptyLeadIn reports them as the manual
     * defines it, and it is the only rule that does.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The fee isn't refundable. In other words, the office won't return the fee.|In other words",
            "The contract states it should be mentioned that deposits are refundable.|it should be mentioned that",
            "It's important to note that date before processing the claim.|It's important to note that",
            "It's important to note that, basically, the museum is, at the end of the day, closed on Mondays."
                + "|It's important to note that;basically;at the end of the day"
        }
    )
    void reportsOnlyTheEmptyLeadIn(String sentence, String phrases, @TempDir Path root) {
        List<JsonNode> findings = CitationFormCommandTest.findings(
            QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
        );
        List<String> expected = List.of(phrases.split(";"));
        assertEquals(Collections.nCopies(expected.size(), "Prose.EmptyLeadIn"), rules(findings));
        assertEquals(
            expected.stream().map(phrase -> sentence.indexOf(phrase) + 1).toList(),
            findings.stream().map(row -> row.get("column").asInt()).toList()
        );
        assertEquals(
            expected.stream().map(TransitionMeaningCommandTest::announcement).toList(),
            findings.stream().map(row -> row.get("message").asString()).toList()
        );
        for (JsonNode finding : findings) {
            assertEquals(INCLUDED, finding.get("path").asString());
            assertEquals(line(root, sentence), finding.get("line").asLong());
        }
    }

    @Test
    void retainsIndependentContractionErrorsInTheMeaningfulRephrasing(@TempDir Path root) {
        String sentence = "The fee is not refundable. In other words, the office will not return the fee.";
        List<JsonNode> findings = CitationFormCommandTest.findings(
            QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
        );
        assertEquals(List.of("English.Contractions", "Prose.EmptyLeadIn", "English.Contractions"), rules(findings));
        assertEquals(
            List.of(
                sentence.indexOf("is not") + 1, sentence.indexOf("In other words") + 1, sentence.indexOf("will not") + 1
            ),
            findings.stream().map(row -> row.get("column").asInt()).toList()
        );
        assertEquals(
            List.of(
                "'is not' writes out in full what a reader speaks as 'isn't'",
                announcement("In other words"),
                "'will not' writes out in full what a reader speaks as 'won't'"
            ),
            findings.stream().map(row -> row.get("message").asString()).toList()
        );
        for (JsonNode finding : findings) {
            assertEquals(INCLUDED, finding.get("path").asString());
            assertEquals(line(root, sentence), finding.get("line").asLong());
            assertEquals("error", finding.get("severity").asString());
        }
    }

    @Test
    void reportsTheContractionAndTheAnnouncementInTheReportedNotingStatement(@TempDir Path root) {
        String sentence = "The supervisor said it is worth noting that the sensor was replaced.";
        List<JsonNode> findings = CitationFormCommandTest.findings(
            QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
        );
        assertEquals(List.of("English.Contractions", "Prose.EmptyLeadIn"), rules(findings));
        assertEquals(
            List.of(
                "'it is' writes out in full what a reader speaks as 'it's'", announcement("it is worth noting that")
            ),
            findings.stream().map(row -> row.get("message").asString()).toList()
        );
        for (JsonNode finding : findings) {
            assertEquals(INCLUDED, finding.get("path").asString());
            assertEquals(line(root, sentence), finding.get("line").asLong());
            assertEquals(sentence.indexOf("it is") + 1, finding.get("column").asInt());
            assertEquals("error", finding.get("severity").asString());
        }
    }

    @Test
    void retainsTheIndependentExclamationInTheServiceExample(@TempDir Path root) {
        String sentence = "Sure! I'd be happy to explain the difference between revenue and profit. "
            + "Let me walk you through it.";
        List<JsonNode> findings = CitationFormCommandTest.findings(
            QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence), ENGLISH
        );
        assertEquals(List.of("Prose.Exclamation"), rules(findings));
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line(root, sentence), finding.get("line").asLong());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(
            "Exclamation point in body text; end the sentence with a period, and set a warning in an "
                + "admonition block such as WARNING: or NOTE:",
            finding.get("message").asString()
        );
    }

    @Test
    @SneakyThrows
    void preservesNativeSelfReferenceEvidenceAndRestoresItsIndependentError(@TempDir Path root) {
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, NATIVE);
        Path reference = root.resolve("bibliography/announcement.adoc");
        Files.writeString(reference, ANNOUNCEMENT + "\n");
        run.document("documents/other.adoc", "= Other\n\n[[costs]]\n== Costs\n\nThe report lists costs.\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, NATIVE.replace(INCLUDE, ANNOUNCEMENT));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(root.resolve(ArchiveIdentityCommandTest.document(ENGLISH))),
            Language.ENGLISH
        ).parsed();
        List<BodyParagraph> contexts = document.facts().structure().references().paragraphs().stream()
            .filter(body -> body.paragraph().text().contains("we will explain")).toList();
        assertEquals(2, contexts.size());
        assertTrue(contexts.getFirst().position() < contexts.getLast().position());
        List<JsonNode> original = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(List.of("Markup.SelfReference"), rules(original));
        assertEquals("bibliography/announcement.adoc", original.getFirst().get("path").asString());
        assertEquals(1, original.getFirst().get("line").asInt());
        assertEquals(ANNOUNCEMENT.indexOf("xref:") + 1, original.getFirst().get("column").asInt());
        assertEquals("error", original.getFirst().get("severity").asString());
        String foreign = ANNOUNCEMENT.replace("#costs", "other.adoc#costs");
        Files.writeString(reference, foreign + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, NATIVE.replace(INCLUDE, foreign));
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
        Files.writeString(reference, ANNOUNCEMENT + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, NATIVE.replace(INCLUDE, ANNOUNCEMENT));
        assertEquals(original, CitationFormCommandTest.findings(run, ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SentenceOpener", "ParagraphBut", "FillerPhrases", "Preamble"})
    void rejectsObsoleteConfigurationKeys(String name, @TempDir Path root) {
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, "The gate is open.");
        run.configured("rules:\n  Prose." + name + ": off\n");
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SentenceOpener", "ParagraphBut", "FillerPhrases", "Preamble"})
    void rejectsObsoleteSuppressionReferences(String name, @TempDir Path root) {
        CommandRun run = QualifierRetirementCommandTest.prepared(
            root, ENGLISH, "// adocent-disable-next-line Prose." + name + "\nThe gate is open."
        );
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    private static String announcement(String phrase) {
        return "'" + phrase + "' announces the statement instead of making it; start with the statement";
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }

    @SneakyThrows
    private static long line(Path root, String sentence) {
        return Files.readString(root.resolve(INCLUDED)).lines().takeWhile(value -> !value.equals(sentence)).count() + 1;
    }
}
