package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ConvertRequest;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.convert.OutputPlacement;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What the commands make of the conversion profiles a configuration file declares.
 *
 * <p>A lint run reads each profile for the cross-references its conditionals break, in English and in
 * Polish alike, and reports them under the rule rejecting a cross-reference to an undeclared anchor, so
 * the configuration and the suppressions addressing that rule address these findings too.
 */
class ProfileCommandTest {

    private static final String RULE = "Markup.XrefTargets";

    private static final Pattern PROFILED = Pattern.compile("Under the conversion profile|W profilu konwersji");

    private static final String PROFILES = """
        convert:
          profiles:
            external:
              attributes:
                external: ""
        """;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void reportsAReferenceAProfileBreaksWhereItIsWritten(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language, PROFILES, "");
        Outcome outcome = run.perform("lint", document(language), "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        assertTrue(valid(outcome.output()), outcome.output());
        List<JsonNode> found = profiled(outcome);
        assertEquals(1, found.size(), outcome.output());
        JsonNode finding = found.getFirst();
        assertEquals(document(language), finding.get("path").asString());
        assertEquals(3, finding.get("line").asInt());
        assertEquals(reference(language).indexOf("xref:") + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(
            WordingCatalog.carried().formatted(
                MarkupMessage.PROFILE_TARGET, "pl".equals(language) ? Language.POLISH : Language.ENGLISH, "external",
                "terms"
            ),
            finding.get("message").asString()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void readsNoProfileWhereTheConfigurationFileDeclaresNone(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language, "", "");
        assertEquals(List.of(), profiled(run.perform("lint", document(language), "--json")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void readsNoProfileWhereTheConfigurationTurnsTheRuleOff(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language, PROFILES, "  " + RULE + ": off\n");
        assertEquals(List.of(), profiled(run.perform("lint", document(language), "--json")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void suppressesAProfileFindingLikeAnyFindingOfTheRule(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language, PROFILES, "");
        Path file = root.resolve(document(language));
        String written = Files.readString(file);
        Files.writeString(
            file,
            written.replace(reference(language), "// adocent-disable-next-line " + RULE + "\n" + reference(language))
        );
        Outcome outcome = run.perform("lint", document(language), "--json");
        assertEquals(List.of(), profiled(outcome), outcome.output() + outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void namesTheFilesOfEveryProfileInTheConversionReport(@TempDir Path root) {
        prepared(root, "en", PROFILES, "");
        Path file = root.resolve(document("en"));
        Files.writeString(root.resolve("document.html"), "<html></html>");
        Files.writeString(root.resolve("document-external.html"), "<html></html>");
        String report = ConvertRequest.of(
            new ProjectRepository(root).required(file), List.of("html"), OutputPlacement.beside(), new ShownPath(root)
        ).reported(new Elapsed(Duration.ofSeconds(1)), new Decoration(false));
        assertTrue(report.contains("document.html"), report);
        assertTrue(report.contains("document-external.html"), report);
        assertTrue(report.contains("2 output files"), report);
    }

    /*
     * The rules that read a document as a whole object to a document written for one rule, so they
     * are turned off, and the configuration of each test follows them.
     */
    private static CommandRun prepared(Path root, String language, String configuration, String rules) {
        CommandRun run = CommandRun.inRepositoryAt(root).initialized();
        run.configured(configuration + "rules:\n" + CommandRun.FRAGMENT_RULES + rules);
        run.document(document(language), text(language));
        return run;
    }

    private static String document(String language) {
        return "pl".equals(language) ? "document.pl.adoc" : "document.adoc";
    }

    private static String text(String language) {
        boolean polish = "pl".equals(language);
        return "= " + (polish ? "Umowa" : "Agreement") + "\n\n" + reference(language)
            + "\n\nifndef::external[]\n[[terms]]\n== " + (polish ? "Warunki" : "Terms") + "\n\n"
            + (polish ? "Płatność następuje w ciągu trzydziestu dni." : "Payment is due within thirty days.")
            + "\nendif::[]\n";
    }

    private static String reference(String language) {
        return "pl".equals(language)
            ? "Warunki opisuje xref:#terms[sekcja warunków]."
            : "The terms are described in xref:#terms[the terms section].";
    }

    private static List<JsonNode> profiled(Outcome outcome) {
        return StreamSupport.stream(LintAnswer.findings(outcome.output()).spliterator(), false)
            .filter(finding -> PROFILED.matcher(finding.get("message").asString()).lookingAt())
            .toList();
    }

    private static boolean valid(String answer) {
        String schema = new CarriedResource("/reference/lint-output.schema.json").text();
        return SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schema)
            .validate(JsonMapper.shared().readTree(answer)).isEmpty();
    }
}
