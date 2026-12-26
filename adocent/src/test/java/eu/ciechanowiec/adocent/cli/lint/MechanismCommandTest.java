package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/**
 * Default CLI acceptance and mutation checks with real initialization and no rule exclusions.
 */
class MechanismCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ABOUT = "== About the Document";

    private static final String SECTION = "[[mechanisms]]\n== Mechanisms\n\n";

    private static final String TABLE = """
        See xref:#access-map[the access table].

        [[access-map]]
        .Access table
        [cols="1,1",options="header"]
        |===
        |Route |Access
        |All other paths |Allowed
        |===
        """;

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource("cases")
    @SneakyThrows
    void acceptsTheControlRejectsOneMutationAndRestoresTheFullVerdict(Change change) {
        CommandRun run = ArchivedSourceProject.prepared(this.root, "en");
        Path included = this.root.resolve(INCLUDED);
        String original = Files.readString(included);
        Files.writeString(this.root.resolve(".adocent/vocabulary.txt"), "Sources\n" + change.vocabulary() + "\n");
        String control = original.replace(ABOUT, SECTION + change.control() + "\n\n" + ABOUT);
        Files.writeString(included, control);
        Outcome accepted = linted(run);
        assertEquals(ExitCode.COMPLETED, accepted.code(), accepted.output() + accepted.diagnostics());
        assertEquals(0, LintAnswer.parsed(accepted).size(), accepted.output());
        Files.writeString(included, original.replace(ABOUT, SECTION + change.mutation() + "\n\n" + ABOUT));
        Outcome rejected = linted(run);
        assertEquals(ExitCode.ERROR_FINDINGS, rejected.code(), rejected.output() + rejected.diagnostics());
        JsonNode findings = LintAnswer.parsed(rejected);
        assertTrue(findings.toString().contains(change.rule()), findings.toString());
        assertTrue(findings.toString().contains(INCLUDED), findings.toString());
        Files.writeString(included, control);
        Outcome restored = linted(run);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output());
        assertEquals(accepted.output(), restored.output());
    }

    private static Stream<Change> cases() {
        return Stream.of(
            new Change("The server uses OAuth 2.0.", "The server uses OAuth 2.", "", "Terminology.WordList"),
            new Change(
                "The _Zzzxqq/widget_ library runs.", "The _Zzzxqq_ library runs.", "Zzzxqq/widget",
                "LanguageTool.MORFOLOGIK_RULE_EN_US"
            ),
            new Change(
                "The _Regional Colour Council (RCC)_ reviews the report.",
                "The _Regional Colour Council (RCC)_ reviews the colour chart.",
                "Regional Colour Council", "English.AmericanSpelling"
            ),
            new Change(TABLE, TABLE.replace("[[access-map]]", "[[access-map]]\n"), "", "Markup.AnchorFormat"),
            new Change(TABLE, TABLE.replace("All other paths", "All other path"), "", "LanguageTool.SEVERAL_OTHER"),
            new Change(
                "The web application firewall (WAF) checks requests.", "The WAF checks requests.", "",
                "Terminology.Acronyms"
            )
        );
    }

    private static Outcome linted(CommandRun run) {
        return run.perform("lint", ArchivedSourceProject.document("en"), CommandGrammar.JSON_OPTION);
    }

    /**
     * One case supplied to the parameterized command test.
     *
     * @param control    the accepted wording
     * @param mutation   the wording that must produce a finding
     * @param vocabulary the declared spellings
     * @param rule       the expected finding identity
     */
    public record Change(String control, String mutation, String vocabulary, String rule) {
    }
}
