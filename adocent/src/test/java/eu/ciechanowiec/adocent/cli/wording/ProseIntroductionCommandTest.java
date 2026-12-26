package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete default controls, one introductory mutation, and restoration in both languages.
 */
class ProseIntroductionCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Structure.NumberedProseIntroduction";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "en|The following two rules apply.",
            "pl|Obowiązują następujące dwa wymagania.",
            "en|The guard goes through the following steps.",
            "pl|Pracownik przechodzi przez następujące etapy.",
            "en|The procedure consists of the following steps.",
            "pl|Procedura składa się z następujących kroków.",
            "en|The guard completes a check through the following steps.",
            "pl|Pracownik kończy kontrolę w następujących krokach.",
            "en|The clerk accepts a parcel through the following steps.",
            "pl|Pracownik przyjmuje paczkę w następujących krokach.",
            "en|The following additional rules apply.",
            "pl|Obowiązują następujące dodatkowe wymagania."
        }
    )
    @SneakyThrows
    void changesOnlyTheIntroductionVerdictAndRestoresTheControl(String language, String invalid, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String body = body(language);
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String valid = "pl".equals(language) ? "Serwer spełnia dwa wymagania."
            : "The rules keep the gate safe.";
        changed(run, original, language, body.replace(valid, invalid));
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of(RULE), findings.stream().map(finding -> finding.get("rule").asString()).toList());
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals("error", findings.getFirst().get("severity").asString());
        assertEquals(3, findings.getFirst().get("column").asInt());
        changed(run, original, language, body);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @Test
    @SneakyThrows
    void acceptsTheNeededPolishIntroductionSuppression(@TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, "pl");
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String example = """
            [.bad-example]
            ====
            // adocent-disable-next-line %s
            Obowiązują następujące dwa wymagania.

            . Usługa waliduje żądania.
            . Usługa szyfruje odpowiedzi.
            ====

            """.formatted(RULE);
        Files.writeString(
            included, original.replace("== Opis dokumentu", example + "== Opis dokumentu")
        );
        assertEquals(List.of(), LintAnswer.findings(run, "pl"));
    }

    private static String body(String language) {
        String prose = "pl".equals(language) ? """
            == Opis dokumentu

            . Serwer spełnia dwa wymagania.
            .. Serwer sprawdza dane.
            .. Serwer szyfruje dane.
            . Serwer zgłasza błędy.
            """ : """
            == About the Document

            . The rules keep the gate safe.
            .. The guard locks the gate. It stays shut.
            .. The clerk keeps the keys. They stay in the box.
            . The guard keeps a log.
            """;
        return prose.stripTrailing();
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String previous = "pl".equals(language) ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(previous, body));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
