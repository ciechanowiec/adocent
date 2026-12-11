package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default command verdicts for heading clauses, actual source wrapping and block margins.
 */
class StructureLayoutCommandTest {

    private static final String POLISH = "pl";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", POLISH})
    @SneakyThrows
    void changesTheDefaultVerdictForStructuralMutations(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String heading = wording(language, "== Odbiór cotygodniowy", "== Weekly Collection");
        String statement = wording(language, "== Odbiór jest cotygodniowy", "== Collection Is Weekly");
        String prose = wording(
            language, "Ten opis dotyczy bramy. Strażnik zamyka drzwi.",
            "The note describes the gate. The guard locks the door."
        );
        String body = heading + "\n\n" + prose + "\n\n[source,text]\n----\nopen\n    closed\n----";
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        changed(run, original, language, body.replace(heading, statement));
        assertRules(run, language, "Structure.DeclarativeHeading");
        changed(run, original, language, body.replace(prose, prose.replace(". ", ".\n")));
        assertRules(run, language, "Markup.ParagraphLineBreak");
        changed(run, original, language, body.replace("\nopen\n", "\n    open\n"));
        assertRules(run, language, "Markup.VerbatimFlushLeft");
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", POLISH})
    @SneakyThrows
    void acceptsDisplayedHeadingsBeforeRejectingDuplicates(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String first = wording(language, "== Sposoby odbioru", "== Collection Methods");
        String second = wording(language, "== Sposoby dostawy", "== Delivery Methods");
        String about = wording(language, "== Opis dokumentu", "== About the Document");
        String sections = first + "\n\n" + wording(
            language, "Urzędnik zbiera formularze.", "The clerk collects the forms."
        )
            + "\n\n" + second + "\n\n" + wording(
                language, "Kurier dostarcza formularze.", "The courier delivers the forms."
            )
            + "\n\n";
        original = original.replace(about, sections + about);
        String english = "The note describes the gate. The guard locks the door. "
            + "The clerk collects the forms. The courier brings the parcel.";
        String prose = wording(
            language,
            "Ten opis dotyczy bramy. Strażnik zamyka drzwi. Sekretarz zbiera dokumenty. Kurier przynosi paczkę.",
            english
        );
        String example = wording(language, "== Jak sortować opakowania", "== How to Sort Packaging");
        original = original.replace(second, "====\n" + example + "\n====\n\n" + second);
        String body = about + "\n\n" + prose;
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        changed(run, original.replace(second, first), language, body);
        assertRules(run, language, "Structure.DuplicateHeading");
    }

    private static String wording(String language, String polish, String english) {
        return POLISH.equals(language) ? polish : english;
    }

    private static void assertRules(CommandRun run, String language, String rule) {
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of(rule), findings.stream().map(finding -> finding.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String old = wording(
            language, "== Opis dokumentu\n\nTen opis dotyczy bramy.",
            "== About the Document\n\nThe note describes the gate."
        );
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(old, body));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
