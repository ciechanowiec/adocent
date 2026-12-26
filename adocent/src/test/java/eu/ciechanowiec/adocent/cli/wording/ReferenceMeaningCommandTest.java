package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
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
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ReferenceMeaningCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String REFERENCE = "bibliography/reference.adoc";

    private static final String CLEAR = "This happened during the storm.";

    private static final String MISSPELLED = "This happened during the storrm.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The roof collapsed. This happened during the storm.",
            "The roof collapsed. The collapse happened during the storm.",
            "The roof collapsed. This happened\nduring the storm.",
            "The roof collapsed. The collapse happened\nduring the storm.",
            ". The tenant pays a rental deposit and monthly rent.\n\n. This rental deposit covers unpaid rent.",
            ". The tenant pays a rental deposit and monthly rent.\n\n. The rental deposit covers unpaid rent.",
            "The landlord inspected the roof. The tenant then spoke to the landlord.",
            "The library proposes longer opening hours and lower fees. Lower fees take priority."
        }
    )
    void preservesCompleteNamesAndClearNearbyReferences(String wording, @TempDir Path root) {
        assertEquals(
            List.of(), LintAnswer.findings(
                SentenceProject.prepared(root, ENGLISH, wording), ENGLISH
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The tenant spoke to the landlord after he inspected the roof.",
            "The library proposes longer opening hours and lower fees. This idea takes priority."
        }
    )
    void leavesUnestablishedReferenceMeaningUnclassified(String wording, @TempDir Path root) {
        assertEquals(
            List.of(), LintAnswer.findings(
                SentenceProject.prepared(root, ENGLISH, wording), ENGLISH
            )
        );
    }

    @Test
    @SneakyThrows
    void retainsIndependentDemonstrativeAgreementAndRestoresThePermission(@TempDir Path root) {
        String control = "These deposits cover unpaid rent.";
        String mutation = "These deposits covers unpaid rent.";
        CommandRun run = SentenceProject.prepared(root, ENGLISH, control);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(input, original.replace(control, mutation));
        SentenceProject.configured(run, ENGLISH, mutation);
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertEquals(
            List.of("LanguageTool.AGREEMENT_SENT_START"),
            findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !line.equals(control)).count() + 1,
            finding.get("line").asLong()
        );
        assertEquals(mutation.indexOf("covers") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals("You should probably use \"cover\".", finding.get("message").asString());
        Files.writeString(input, original);
        SentenceProject.configured(run, ENGLISH, control);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void preservesSeparateNativeReferencesAndTheirIndependentSpellingFindings(@TempDir Path root) {
        String wording = """
            . The roof collapsed.
            include::reference.adoc[]

            . The ceiling collapsed.
            include::reference.adoc[]""";
        CommandRun run = SentenceProject.prepared(root, ENGLISH, wording);
        Path reference = root.resolve(REFERENCE);
        Files.writeString(reference, CLEAR + "\n");
        SentenceProject.configured(run, ENGLISH, wording.replace("include::reference.adoc[]", CLEAR));
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(root.resolve(ArchivedSourceProject.document(ENGLISH))),
            Language.ENGLISH
        ).parsed();
        List<BodyParagraph> contexts = document.facts().structure().references().paragraphs().stream()
            .filter(body -> body.paragraph().text().contains(CLEAR)).toList();
        assertEquals(2, contexts.size());
        assertTrue(contexts.getFirst().position() < contexts.getLast().position());
        assertTrue(contexts.getFirst().paragraph().text().contains("roof"));
        assertTrue(contexts.getLast().paragraph().text().contains("ceiling"));
        Files.writeString(reference, MISSPELLED + "\n");
        SentenceProject.configured(
            run, ENGLISH, wording.replace("include::reference.adoc[]", MISSPELLED)
        );
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertEquals(
            List.of(MISSPELLED.indexOf("storrm") + 1),
            findings.stream().map(row -> row.get("column").asInt()).toList()
        );
        for (JsonNode finding : findings) {
            assertEquals("LanguageTool.MORFOLOGIK_RULE_EN_US", finding.get("rule").asString());
            assertEquals(REFERENCE, finding.get("path").asString());
            assertEquals(1, finding.get("line").asInt());
            assertEquals("error", finding.get("severity").asString());
            assertEquals("Possible spelling mistake found.", finding.get("message").asString());
        }
        Files.writeString(reference, CLEAR + "\n");
        SentenceProject.configured(run, ENGLISH, wording.replace("include::reference.adoc[]", CLEAR));
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"BareDemonstrative", "ParagraphDemonstrative"})
    void rejectsObsoleteConfigurationKeys(String name, @TempDir Path root) {
        CommandRun run = SentenceProject.prepared(root, ENGLISH, "The gate is open.");
        run.configured("rules:\n  Prose." + name + ": off\n");
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"BareDemonstrative", "ParagraphDemonstrative"})
    void rejectsObsoleteSuppressionReferences(String name, @TempDir Path root) {
        CommandRun run = SentenceProject.prepared(
            root, ENGLISH, "// adocent-disable-next-line Prose." + name + "\n" + CLEAR
        );
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Prose." + name), outcome.diagnostics());
    }
}
