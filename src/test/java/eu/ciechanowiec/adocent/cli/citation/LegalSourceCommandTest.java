package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/**
 * Legal source kinds and requirements exercised through the current application's command boundary.
 */
class LegalSourceCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void checksTheLegalTypeAndRestoresTheDefaultVerdict(Language language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language.label());
        SourceNotation notation = new SourceNotation(language.label());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String kind = word("polishPosition.stanowisko", language);
        String fields = "Type:: Polish authority position\nKind:: " + kind + "\nIssuing body:: "
            + (language == Language.POLISH ? "Archiwum" : "Archive") + "\nDate:: 2026";
        String control = original.replace(notation.fields("Type:: Report"), notation.fields(fields));
        Files.writeString(included, control);
        String document = ArchivedSourceProject.document(language.label());
        Outcome accepted = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, accepted.code(), accepted.output() + accepted.diagnostics());
        assertEquals(0, LintAnswer.findings(accepted.output()).size());
        Files.writeString(
            included, control.replace(
                notation.fields("Kind:: " + kind), notation.fields("Kind:: " + word("polishRuling.decyzja", language))
            )
        );
        assertFinding(run.perform(LINT, document, JSON), "Source.FieldSchema");
        Files.writeString(included, control.replace(notation.fields("Date:: 2026") + "\n", ""));
        assertFinding(run.perform(LINT, document, JSON), "Source.TypeSchema");
        Files.writeString(included, control);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(accepted.code(), restored.code(), restored.output() + restored.diagnostics());
        assertEquals(accepted.output(), restored.output());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void checksActRequirementsAndPreservesTheAmendmentSeparator(Language language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language.label());
        SourceNotation notation = new SourceNotation(language.label());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String fields = "Type:: Polish legal act\nKind:: " + word("polishAct.ustawa", language)
            + "\nIssuing body:: Sejm\nStatus:: " + WordingCatalog.carried().text(
                new LegalValue("source.actStanding.inForce"), language
            ) + "\nPromulgated in:: Dz. U. z 2024 r. poz. 18\nLaw as of:: 2026\n"
            + "Later amendments:: Dz. U. z 2024 r. poz. 96; Dz. U. z 2026 r. poz. 176";
        String control = QuoteLocatedActCommandTest.archived(root, original, language)
            .replace(notation.fields("Type:: Report"), notation.fields(fields));
        QuoteLocatedCommandTest.committed(root, included, control);
        String document = ArchivedSourceProject.document(language.label());
        Outcome accepted = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, accepted.code(), accepted.output() + accepted.diagnostics());
        assertEquals(0, LintAnswer.findings(accepted.output()).size());
        Files.writeString(included, control.replace(notation.fields("Law as of:: 2026") + "\n", ""));
        assertFinding(run.perform(LINT, document, JSON), "Source.TypeSchema");
        Files.writeString(included, control);
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(accepted.output(), restored.output());
    }

    private static String word(String form, Language language) {
        return WordingCatalog.carried().text(new LegalValue("source.form." + form), language);
    }

    private static void assertFinding(Outcome outcome, String rule) {
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        JsonNode findings = LintAnswer.findings(outcome.output());
        assertEquals(1, findings.size(), outcome.output());
        assertEquals(rule, findings.get(0).get("rule").asString());
        assertEquals(INCLUDED, findings.get(0).get("path").asString());
        assertTrue(findings.get(0).get("line").asInt() > 0);
    }
}
