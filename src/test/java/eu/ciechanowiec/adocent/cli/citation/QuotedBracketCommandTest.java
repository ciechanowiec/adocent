package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Footnote escaping is source notation, while an inline excerpt displays the original closing bracket.
 */
class QuotedBracketCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String GATE = "The gate is open.";

    private static final int ELLIPSIS = 0x2026;

    private static final String ORIGINAL = "The [gate] is open; " + Character.toString(ELLIPSIS);

    private static final String ORDINARY = "footnote:[An ordinary note; more.]";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesTheDisplayedBracketQuoteAndStillRejectsAnAuthoredSemicolon(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String control = controlled(run, input, language);
        Files.writeString(root.resolve(".adocent/resources/sources/record.txt"), ORIGINAL);
        Files.writeString(input, control);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record exact bracket quotation");
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String mutated = control.replace("+\".]", "+\".]" + ORDINARY);
        Files.writeString(input, mutated);
        List<JsonNode> found = LintAnswer.findings(run, language);
        assertEquals(List.of("Prose.Semicolons"), found.stream().map(node -> node.get("rule").asString()).toList());
        JsonNode finding = found.getFirst();
        String line = mutated.lines().filter(text -> text.contains(ORDINARY)).findFirst().orElseThrow();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            mutated.lines().takeWhile(text -> !text.contains(ORDINARY)).count() + 1,
            finding.get("line").asLong()
        );
        assertEquals(line.indexOf(ORDINARY) + ORDINARY.indexOf(';') + 1, finding.get("column").asInt());
        Files.writeString(input, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @SneakyThrows
    private static String controlled(CommandRun run, Path input, String language) {
        String prior = "pl".equals(language) ? "Ten opis dotyczy bramy." : "The note describes the gate.";
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        String sentence = ("pl".equals(language) ? "Dokument cytuje " : "The notice quotes ") + "\"" + ORIGINAL + "\".";
        String about = heading + "\n\n" + sentence;
        run.configured("document:\n  about: |-\n" + about.indent(4) + "rules: {}\n");
        return Files.readString(input).replace(prior, sentence).replace(digest(GATE), digest(ORIGINAL))
            .replace("\"+" + GATE + "+\"", "\"+" + ORIGINAL.replace("]", "\\]") + "+\"");
    }

    @SneakyThrows
    private static String digest(String text) {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))
        );
    }
}
