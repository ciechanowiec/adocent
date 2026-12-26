package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class MeaningCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    /*
     * A raw no-break space is reported by its own markup rule and by no rule that reads the meaning.
     */
    private static final char NO_BREAK = 0xA0;

    @ParameterizedTest
    @MethodSource("permitted")
    void acceptsTheMeaningBearingWording(String language, String sentence, @TempDir Path root) {
        List<String> expected = sentence.indexOf(NO_BREAK) < 0 ? List.of() : List.of("Markup.NoBreakSpace");
        assertEquals(
            expected, findings(root, language, sentence).stream().map(row -> row.get("rule").asString()).toList()
        );
    }

    private static Stream<Arguments> permitted() {
        return Stream.of(
            Arguments.of(
                ENGLISH, "The treated plants grew significantly taller than the untreated plants. "
                    + "The difference passed the stated statistical test at a probability threshold of 0.05."
            ),
            Arguments.of(ENGLISH, "A seamless tube has no welded seam."),
            Arguments.of(ENGLISH, "The tube is formed seamlessly, without a welded joint."),
            Arguments.of(ENGLISH, "The final outcome differs from the interim outcome."),
            Arguments.of(ENGLISH, "The final" + NO_BREAK + "outcome differs from the interim outcome."),
            Arguments.of(ENGLISH, "The mediator will facilitate the discussion without representing either party."),
            Arguments.of(ENGLISH, "The account name labels an account. The username labels a person."),
            Arguments.of(ENGLISH, "The airman repairs aircraft and doesn't fly them."),
            Arguments.of(ENGLISH, "The train steward checks tickets."),
            Arguments.of(ENGLISH, "The acid test uses hydrochloric acid to identify the mineral."),
            Arguments.of(ENGLISH, "A quantum leap is a transition between discrete energy levels."),
            Arguments.of(ENGLISH, "Financial leverage is the ratio of debt to equity."),
            Arguments.of(ENGLISH, "The fund is leveraged because it uses borrowed money."),
            Arguments.of(ENGLISH, "The fund is leveraging its equity by borrowing money."),
            Arguments.of(ENGLISH, "The outer wall is severely damaged, but the inner wall is slightly damaged."),
            Arguments.of("pl", "Rura nie ma spoiny."),
            Arguments.of("pl", "Mediator prowadzi dyskusję bez reprezentowania stron.")
        );
    }

    /*
     * The lexical corpora leave literally and dosłownie alone. Prose.WeakeningWords reports them wherever
     * they occur, as the manual defines it, and it is the only rule that does.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"en|Translate the sentence literally.|literally", "pl|Przetłumacz zdanie dosłownie.|dosłownie"}
    )
    void reportsOnlyTheWeakeningWord(String language, String sentence, String word, @TempDir Path root) {
        List<JsonNode> findings = findings(root, language, sentence);
        assertEquals(
            List.of("Prose.WeakeningWords"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(sentence.indexOf(word) + 1, findings.getFirst().get("column").asInt());
    }

    @Test
    void retainsTheFixedSpellingCorrection(@TempDir Path root) {
        List<JsonNode> findings = findings(root, ENGLISH, "The e-mail address is current.");
        assertEquals(
            List.of("Terminology.WordList"), findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(5, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The study counted chairmen and chairwomen separately.",
            "Administrators have special rights that ordinary users lack."
        }
    )
    void preservesStatedIdentityAndAccessDistinctions(String sentence, @TempDir Path root) {
        assertEquals(List.of(), findings(root, ENGLISH, sentence));
    }

    @Test
    void preservesLiteralQuantumJump(@TempDir Path root) {
        assertEquals(
            List.of(), findings(root, ENGLISH, "The model describes a quantum jump between two energy states.")
        );
    }

    @Test
    void retainsPolishSpellingEnforcement(@TempDir Path root) {
        List<JsonNode> findings = findings(root, "pl", "Kaucjaa zabezpiecza zwrot klucza.");
        assertEquals(
            List.of("LanguageTool.MORFOLOGIK_RULE_PL_PL"),
            findings.stream().map(finding -> finding.get("rule").asString()).toList()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(1, findings.getFirst().get("column").asInt());
    }

    @SneakyThrows
    private static List<JsonNode> findings(Path root, String language, String sentence) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = "pl".equals(language) ? "Ten opis dotyczy bramy." : "The note describes the gate.";
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + "rules: {}\n");
        Files.writeString(input, original.replace(previous, sentence));
        return LintAnswer.findings(run, language);
    }
}
