package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceActMessage;
import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.rule.source.ActArchive;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The compiled command reports an act's wrong unit at the locator and restores the clean verdict.
 */
class QuoteLocatedActCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ARCHIVE = ".adocent/resources/sources/act.html";

    private static final String GATE = "The gate is open.";

    @ParameterizedTest
    @MethodSource("sources")
    @SneakyThrows
    void verifiesActLocationsAndTheJsonAnswerInBothLanguages(Language language, String outer, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language.label());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        SourceNotation notation = new SourceNotation(language.label());
        String form = "art.".equals(outer) ? "ustawa" : "rozporzadzenie";
        String fields = "Type:: Polish legal act\nKind:: " + word("source.form.polishAct." + form, language)
            + "\nIssuing body:: Sejm\nStatus:: " + word("source.actStanding.inForce", language)
            + "\nPromulgated in:: Dz. U. z 2024 r. poz. 18\nLaw as of:: 2026";
        String control = archived(root, original, language, outer).replace(
            notation.fields("Type:: Report"), notation.fields(fields)
        );
        QuoteLocatedCommandTest.committed(root, included, control);
        assertClean(QuoteLocatedCommandTest.lint(run, language.label()));
        Files.writeString(included, control.replace(outer + " 1", outer + " 2"));
        Outcome misplaced = QuoteLocatedCommandTest.lint(run, language.label());
        JsonNode finding = QuoteLocatedCommandTest.locatedAt(misplaced, control);
        assertEquals(
            WordingCatalog.carried().formatted(
                SourceActMessage.ACT_ELSEWHERE, language, outer + " 2", ARCHIVE, outer + " 1"
            ),
            finding.get("message").asString()
        );
        String schema = new CarriedResource("/reference/lint-output.schema.json").text();
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(schema).validate(JsonMapper.builder().build().readTree(misplaced.output()))
        );
        Files.writeString(included, control.replace(outer + " 1", "page 1"));
        assertTrue(
            LintAnswer.findings(QuoteLocatedCommandTest.lint(run, language.label()).output()).valueStream()
                .anyMatch(found -> "Source.QuoteLocated".equals(found.get("rule").asString()))
        );
        Files.writeString(included, control);
        assertClean(QuoteLocatedCommandTest.lint(run, language.label()));
    }

    /**
     * Replaces the line-addressed text archive with an article-addressed HTML act.
     *
     * @param root     the initialized writing project
     * @param original the source record and citation before replacement
     * @param language the language of the writing project
     * @return the updated record and citation with their current digest
     */
    @SneakyThrows
    static String archived(Path root, String original, Language language) {
        return archived(root, original, language, "art.");
    }

    @SneakyThrows
    private static String archived(Path root, String original, Language language, String outer) {
        String heading = "art.".equals(outer) ? "Art." : outer;
        byte[] bytes = new ActArchive(List.of(List.of(heading + " 1. " + GATE, heading + " 2. The road is closed.")))
            .bytes("html");
        Files.write(root.resolve(ARCHIVE), bytes);
        return original.replace(".adocent/resources/sources/record.txt", ARCHIVE)
            .replace(QuoteLocatedPdfCommandTest.recorded(original), QuoteLocatedPdfCommandTest.digest(bytes))
            .replace(new SourceNotation(language.label()).line() + " 1", outer + " 1");
    }

    private static Stream<Arguments> sources() {
        return Stream.of(Language.values()).flatMap(
            language -> Stream.of("art.", "§")
                .map(outer -> Arguments.of(language, outer))
        );
    }

    private static String word(String identity, Language language) {
        return WordingCatalog.carried().text(new LegalValue(identity), language);
    }

    private static void assertClean(Outcome outcome) {
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals(0, LintAnswer.findings(outcome.output()).size());
    }
}
