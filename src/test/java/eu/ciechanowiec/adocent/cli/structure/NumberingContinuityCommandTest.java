package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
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

/**
 * Default bilingual lint verdicts, source locations and suppressions for detached tables.
 */
class NumberingContinuityCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Structure.NumberedParagraphs";

    @ParameterizedTest
    @MethodSource("cases")
    @SneakyThrows
    void reportsAndSuppressesOnlyTheBrokenBoundary(String language, boolean introduction, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String valid = body(language, introduction);
        changed(run, original, language, valid);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String broken = valid.replace("\n+\n", "\n\n");
        String opening = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        broken = introduction ? broken.replace(". " + opening, opening) : broken;
        changed(run, original, language, broken);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of(RULE), findings.stream().map(finding -> finding.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(introduction ? 1 : 3, finding.get("column").asInt());
        String reported = introduction ? opening
            : ". " + wording(language, "The courier brings the parcel.", "Kurier przynosi paczkę.");
        String written = Files.readString(root.resolve(INCLUDED));
        assertEquals(
            written.lines().takeWhile(line -> !line.equals(reported)).count() + 1,
            finding.get("line").asLong()
        );
        changed(
            run, original, language, broken.replace(
                reported,
                "// adocent-disable-next-line " + RULE + "\n" + reported
            )
        );
        assertEquals(List.of(), LintAnswer.findings(run, language));
        changed(run, original, language, valid);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    private static Stream<Arguments> cases() {
        return Stream.of("en", "pl").flatMap(
            language -> Stream.of(
                Arguments.of(language, true), Arguments.of(language, false)
            )
        );
    }

    private static String body(String language, boolean introduction) {
        String heading = wording(language, "== About the Document", "== Opis dokumentu");
        String opening = ". " + wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String first = ". " + wording(language, "The clerk collects the forms.", "Urzędnik zbiera formularze.");
        String second = ". " + wording(language, "The guard locks the door.", "Strażnik zamyka drzwi.");
        String table = "[cols=\"1,1\",options=\"header\"]\n|===\n"
            + wording(language, "|Gate |Door\n|Open |Closed", "|Brama |Drzwi\n|Otwarte |Zamknięte") + "\n|===";
        String ending = ". " + wording(language, "The courier brings the parcel.", "Kurier przynosi paczkę.")
            + "\n. " + wording(language, "The office keeps the forms.", "Urząd przechowuje formularze.");
        return heading + "\n\n" + (introduction ? opening : first + "\n" + second)
            + "\n+\n" + table + "\n" + ending;
    }

    private static String wording(String language, String english, String polish) {
        return "pl".equals(language) ? polish : english;
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String previous = wording(
            language, "== About the Document\n\nThe note describes the gate.",
            "== Opis dokumentu\n\nTen opis dotyczy bramy."
        );
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(previous, body));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
