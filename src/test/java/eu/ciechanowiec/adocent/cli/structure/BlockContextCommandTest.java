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
 * Native block context reaches the complete default command without disabling other rules.
 */
class BlockContextCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @MethodSource("mutations")
    @SneakyThrows
    void changesOneStructuralFactAndRestoresTheDefaultControl(
        String language, String mutation, String rule, @TempDir Path root
    ) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String body = body(language);
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        changed(run, original, language, mutated(body, mutation));
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of(rule), findings.stream().map(finding -> finding.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals("error", findings.getFirst().get("severity").asString());
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    private static Stream<Arguments> mutations() {
        return Stream.of("en", "pl").flatMap(
            language -> Stream.of(
                Arguments.of(language, "title", "Markup.AnchorFormat"),
                Arguments.of(language, "colon", "Structure.NumberedParagraphs")
            )
        );
    }

    private static String mutated(String body, String mutation) {
        return "title".equals(mutation) ? body.replaceAll("(?m)^\\.[^ .].*\\n", "")
            : body.replace(":\n+", "\n+");
    }

    private static String body(String language) {
        String title = "pl".equals(language) ? "Opis dokumentu" : "About the Document";
        String introduction = "pl".equals(language) ? "Serwer sprawdza żądania:" : "The service validates requests:";
        String caption = "pl".equals(language) ? "Nazwy wszystkich części bramy"
            : "The names of all the parts of the gate";
        String ending = "pl".equals(language) ? "Strażnik czyta xref:#gate-parts[listę części bramy]."
            : "The guard reads xref:#gate-parts[the gate parts].";
        return "== " + title + "\n\n. " + introduction + "\n+\n[[gate-parts]]\n." + caption
            + "\n....\nleft\nright\n....\n. " + ending;
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String previous = "pl".equals(language) ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(previous, body));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
