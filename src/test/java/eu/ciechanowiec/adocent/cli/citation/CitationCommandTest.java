package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete default commands retain wrapped citation quotes and ordinary-reference note classification.
 */
class CitationCommandTest {

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void rejectsTheActualWrappedQuoteMutationAndRestoresTheDefaultVerdict(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        ArchivedSourceProject.allowingLineBreaks(run, language);
        String name = ArchivedSourceProject.document(language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String wrapped = original.replace("\"+The gate is open.+\"", "\"+The gate\nis open.+\"");
        Files.writeString(input, wrapped);
        Outcome control = run.perform(LINT, name, JSON);
        assertEquals(ExitCode.COMPLETED, control.code(), control.output() + control.diagnostics());
        assertEquals(0, LintAnswer.findings(control.output()).size(), control.output());
        Files.writeString(input, wrapped.replace("is open.+\"", "is closed.+\""));
        Outcome rejected = run.perform(LINT, name, JSON);
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.findings(rejected.output());
        JsonNode quote = findings.valueStream().filter(
            finding -> "Source.QuoteFound".equals(finding.get("rule").asString())
        ).findFirst().orElseThrow();
        assertEquals(INCLUDED, quote.get("path").asString());
        assertEquals(
            original.lines().takeWhile(line -> !line.contains("footnote:")).count() + 1, quote.get("line").asLong()
        );
        assertEquals(List.of("Source.QuoteFound"), rules(rejected), rejected.output());
        assertEquals(
            original.lines().filter(line -> line.contains("footnote:")).findFirst().orElseThrow()
                .indexOf("<<record>>") + 1, quote.get("column").asInt()
        );
        Outcome plain = run.perform(LINT, name);
        assertEquals(ExitCode.ERROR_FINDINGS, plain.code());
        assertTrue(plain.output().contains("Source.QuoteFound"), plain.output());
        Files.writeString(input, wrapped);
        Outcome restored = run.perform(LINT, name, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void protectsLiteralCitationPayloadsInTheCompleteDefaultCommand(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        ArchivedSourceProject.allowingLineBreaks(run, language);
        String text = protectedDocument(root);
        Outcome outcome = run.perform(LINT, ArchivedSourceProject.document(language), JSON);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals(0, LintAnswer.findings(outcome.output()).size(), outcome.output());
        assertEquals(text, Files.readString(root.resolve(INCLUDED)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void keepsOrdinaryNoteClassificationSeparateFromReferenceFormAndResolution(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String claim = original.lines().filter(line -> line.contains("footnote:gate[")).findFirst().orElseThrow();
        String written = original.replace(claim, "[[ordinary]]" + claim + "footnote:[Inferred from: <<ordinary>>?]");
        Files.writeString(input, written);
        Outcome ordinary = run.perform(LINT, ArchivedSourceProject.document(language), JSON);
        assertEquals(ExitCode.ERROR_FINDINGS, ordinary.code(), ordinary.output() + ordinary.diagnostics());
        assertEquals(List.of("Markup.InternalReferences"), rules(ordinary), ordinary.output());
        Files.writeString(input, written.replace("<<ordinary>>", "<<missing>>"));
        Outcome unresolved = run.perform(LINT, ArchivedSourceProject.document(language), JSON);
        assertEquals(ExitCode.ERROR_FINDINGS, unresolved.code(), unresolved.output() + unresolved.diagnostics());
        assertEquals(
            List.of("Markup.InternalReferences", "Markup.XrefTargets"), rules(unresolved), unresolved.output()
        );
        Files.writeString(input, original);
        Outcome restored = run.perform(LINT, ArchivedSourceProject.document(language), JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(List.of(), rules(restored));
    }

    @SneakyThrows
    private static String protectedDocument(Path root) {
        Path input = root.resolve(INCLUDED);
        Path archive = root.resolve(".adocent/resources/sources/record.txt");
        String bytes = "The `gate` is open; <<literal>>. The path is C:\\notes and the label is [open].";
        String digest = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(bytes.getBytes(StandardCharsets.UTF_8))
        );
        String original = Files.readString(input);
        String text = original.replace(
            "\"+The gate is open.+\"",
            "\"+The `gate` is\nopen; <<literal>>. The path is C:\\notes and the label is [open\\].+\""
        ).replaceFirst("SHA-256::.*", "SHA-256:: `+" + digest + "+`");
        Files.writeString(archive, bytes);
        Files.writeString(input, text);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record protected citation evidence");
        return text;
    }

    private static List<String> rules(Outcome outcome) {
        return StreamSupport.stream(
            LintAnswer.findings(outcome.output()).spliterator(), false
        ).map(finding -> finding.get("rule").asString()).sorted().toList();
    }
}
