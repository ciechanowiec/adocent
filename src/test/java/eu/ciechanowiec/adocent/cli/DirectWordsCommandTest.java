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
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class DirectWordsCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ACTION = "analysis of the data.";

    private static final String ADVICE
        = "'%s' expresses an action; use '%s' directly while keeping the rest of the sentence";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The analyst performs an analysis of the data.|analysis|performs an analysis of|analyze",
            "The committee performs an assessment of the bids.|assessment|performs an assessment of|assess",
            "The committee makes a decision about the release.|decision|makes a decision about|decide",
            "The analyst doesn't perform an analysis of the data.|analysis|doesn't perform an analysis of|analyze",
            "The committee doesn't make a decision about the release.|decision|doesn't make a decision about|decide",
            "We performed an analysis of the data.|analysis|performed an analysis of|analyze",
            "The committee made a decision about the release.|decision|made a decision about|decide",
            "The analyst will perform an analysis of the data.|analysis|will perform an analysis of|analyze",
            "The analyst is performing an analysis of the data.|analysis|is performing an analysis of|analyze"
        }
    )
    void rejectsCompleteOrdinaryActionsWithoutLosingQualification(
        String sentence, String noun, String phrase, String verb
    ) {
        List<JsonNode> findings = findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence));
        assertEquals(List.of("Prose.BuriedVerb"), rules(findings));
        assertFinding(findings.getFirst(), sentence, noun, ADVICE.formatted(phrase, verb));
    }

    @Test
    void checksBothCompleteActionsOfTheGuidelineExample() {
        String sentence = "The committee performs an assessment of the bids and makes a decision about the award.";
        List<JsonNode> findings = findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence));
        assertEquals(List.of("Prose.BuriedVerb", "Prose.BuriedVerb"), rules(findings));
        assertFinding(
            findings.getFirst(), sentence, "assessment", ADVICE.formatted("performs an assessment of", "assess")
        );
        assertFinding(
            findings.getLast(), sentence, "decision", ADVICE.formatted("makes a decision about", "decide")
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The team will commence the test.|commence|start",
            "The team commences the test.|commences|starts",
            "The team commenced the test.|commenced|started",
            "The team is commencing the test.|commencing|starting",
            "The team won't commence the test.|commence|start",
            "The testers commence the tests.|commence|start"
        }
    )
    void rejectsTheOrdinaryTransitiveSenseWithItsActualInflection(
        String sentence, String verb, String plain
    ) {
        List<JsonNode> findings = findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence));
        assertEquals(List.of("Prose.Formal"), rules(findings));
        assertFinding(
            findings.getFirst(), sentence, verb,
            "'%s' means '%s' in this complete transitive construction".formatted(verb, plain)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"The terms are outlined herein.", "The activities are listed herein.",
            "The terms aren't outlined herein."}
    )
    void asksForPlainWordingWithoutDeletingOrChoosingTheScope(String sentence) {
        List<JsonNode> findings = findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence));
        assertEquals(List.of("Prose.Formal"), rules(findings));
        assertFinding(
            findings.getFirst(), sentence, "herein",
            "Use plainer wording for 'herein' while preserving the intended scope"
        );
    }

    @Test
    void retainsTheIndependentContractionAlongsideTheScopeAdvice() {
        String sentence = "The terms are not outlined herein.";
        List<JsonNode> findings = findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence));
        assertEquals(List.of("English.Contractions", "Prose.Formal"), rules(findings));
        assertFinding(
            findings.getFirst(), sentence, "are not",
            "'are not' writes out in full what a reader speaks as 'aren't'"
        );
        assertFinding(
            findings.getLast(), sentence, "herein",
            "Use plainer wording for 'herein' while preserving the intended scope"
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The terms are outlined in this document.",
            "The terms are outlined `herein`.",
            "The terms are outlined `in red and` herein.",
            "[quote]\n____\nThe terms are outlined herein.\n____",
            "The word herein has six letters.",
            "The analyst analyzes the data.",
            "The committee assesses the bids.",
            "The committee decides about the release.",
            "The committee assesses the bids and decides which bidder receives the contract.",
            "The team will start the test.",
            "The system provides a version of the model.",
            "The server provides documentation for the users.",
            "The lab provides a solution for the test. The solution contains salt and water.",
            "The archive provides a notification of the decision. The notice is a saved document.",
            "The team performs an analysis of variance.",
            "The analyst performs a chemical analysis of the sample.",
            "The committee makes a final decision about the release.",
            "The clerk makes a decision about the release available to the public.",
            "The editor makes an adjustment visible.",
            "The report makes an assumption explicit.",
            "The replay makes an attempt visible.",
            "The portal makes an examination available.",
            "The play ends with a resolution of the conflict. The actors perform the resolution of the conflict.",
            "The analyst performs an `analysis` of the data.",
            "The analyst performs `a simulation and` an analysis of the data.",
            "[quote]\n____\nThe analyst performs an analysis of the data.\n____",
            "The `commence` command starts the test.",
            "The label uses the verb commence.",
            "The student will commence at the university.",
            "The team will commence `the briefing before` the test.",
            "[quote]\n____\nThe team will commence the test.\n____",
            "The team follows the formal procurement process.",
            "The Human Resources department manages recruitment."
        }
    )
    void preservesArtifactsTechnicalRolesModifiersCausativesAndProtectedWording(String sentence) {
        assertEquals(List.of(), findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The Beatles perform an analysis of the score.",
            "The analyst performs an analysis of the Thames.",
            "The Beatles commence the concert.",
            "The Beatles are listed herein.",
            "The team provides support for users.",
            "The bracket provides support for the beam.",
            "The supplier provides a support for the beam. The steel support carries the load.",
            "The team provides support for users by answering questions.",
            "The supplier provides support for the beam by delivering a steel column.",
            "The framework performs the resolution of dependencies.",
            "Herein, the findings guide the later work.",
            "Only the terms listed herein apply to this agreement.",
            "If the sample is ready, the team will commence the test.",
            "The team's commencing the test.",
            "The meeting will commence at noon."
        }
    )
    void leavesOtherRolesScopeAndUnsupportedSyntaxUnclassified(String sentence) {
        assertEquals(List.of(), findings(QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The analyst performs an analysis of the data.|analysis of the data|Prose.BuriedVerb",
            "The terms are outlined herein.|outlined herein|Prose.Formal",
            "The team will commence the test.|commence the test|Prose.Formal"
        }
    )
    @SneakyThrows
    void protectsTheWholeDeclaredNameAndRestoresTheOrdinaryReading(
        String sentence, String name, String rule
    ) {
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, sentence);
        Path vocabulary = root.resolve(".adocent/vocabulary.txt");
        String original = Files.readString(vocabulary);
        List<JsonNode> ordinary = findings(run);
        assertEquals(List.of(rule), rules(ordinary));
        Files.writeString(vocabulary, original + name + "\n");
        assertEquals(List.of(), findings(run));
        Files.writeString(vocabulary, original);
        assertEquals(ordinary, findings(run));
    }

    @Test
    @SneakyThrows
    void retainsIndependentAgreementInAnArtifactPermissionAndRestoresIt() {
        String control = "The system provides a version of the model. These deposits cover unpaid rent.";
        String mutation = control.replace("cover", "covers");
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, control);
        assertEquals(List.of(), findings(run));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(control, mutation));
        QualifierRetirementCommandTest.configured(run, ENGLISH, mutation);
        List<JsonNode> findings = findings(run);
        assertEquals(List.of("LanguageTool.AGREEMENT_SENT_START"), rules(findings));
        assertFinding(findings.getFirst(), mutation, "covers", "You should probably use \"cover\".");
        Files.writeString(input, original);
        QualifierRetirementCommandTest.configured(run, ENGLISH, control);
        assertEquals(List.of(), findings(run));
    }

    @Test
    @SneakyThrows
    void retainsSeparateNativeContextsAndThePhysicalNounAcrossIncludes() {
        String wording = """
            . The analyst performs an
            include::action.adoc[]

            . The analyst performs `a simulation and` an
            include::action.adoc[]""";
        CommandRun run = QualifierRetirementCommandTest.prepared(root, ENGLISH, wording);
        Path action = root.resolve("bibliography/action.adoc");
        Files.writeString(action, ACTION + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, wording.replace("include::action.adoc[]", ACTION));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(root.resolve(ArchiveIdentityCommandTest.document(ENGLISH))),
            Language.ENGLISH
        ).parsed();
        List<BodyParagraph> bodies = document.facts().structure().references().paragraphs().stream()
            .filter(body -> body.paragraph().text().contains(ACTION)).toList();
        assertEquals(2, bodies.size());
        assertTrue(bodies.getFirst().position() < bodies.getLast().position());
        assertTrue(bodies.getLast().paragraph().text().contains("simulation"));
        List<JsonNode> original = findings(run);
        assertEquals(List.of("Prose.BuriedVerb"), rules(original));
        JsonNode finding = original.getFirst();
        assertEquals("bibliography/action.adoc", finding.get("path").asString());
        assertEquals(1, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(ADVICE.formatted("performs an analysis of", "analyze"), finding.get("message").asString());
        String method = "analysis of variance.";
        Files.writeString(action, method + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, wording.replace("include::action.adoc[]", method));
        assertEquals(List.of(), findings(run));
        Files.writeString(action, ACTION + "\n");
        QualifierRetirementCommandTest.configured(run, ENGLISH, wording.replace("include::action.adoc[]", ACTION));
        assertEquals(original, findings(run));
    }

    private static List<JsonNode> findings(CommandRun run) {
        return CitationFormCommandTest.findings(run, ENGLISH);
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }

    @SneakyThrows
    private void assertFinding(JsonNode finding, String sentence, String token, String message) {
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            Files.readString(root.resolve(INCLUDED)).lines().takeWhile(line -> !line.equals(sentence)).count() + 1,
            finding.get("line").asLong()
        );
        assertEquals(sentence.indexOf(token) + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(message, finding.get("message").asString());
    }
}
