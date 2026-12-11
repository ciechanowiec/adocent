package eu.ciechanowiec.adocent.cli.wording;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * An English archived-source project whose description is one chosen sentence, and the readings the
 * wording command tests take of what lint found in it.
 */
@UtilityClass
final class EnglishDescription {

    @SneakyThrows
    static CommandRun prepared(Path root, String sentence) {
        CommandRun run = ArchivedSourceProject.prepared(root, "en");
        Path input = root.resolve(ArchivedSourceProject.INCLUDED);
        Files.writeString(input, Files.readString(input).replace("The note describes the gate.", sentence));
        configured(run, sentence);
        return run;
    }

    static void configured(CommandRun run, String sentence) {
        run.configured("document:\n  about: |-\n" + ("== About the Document\n\n" + sentence).indent(4) + "rules: {}\n");
    }

    /*
     * The line of the included entry that holds the sentence, counted from one.
     */
    @SneakyThrows
    static long line(Path root, String sentence) {
        return Files.readString(root.resolve(ArchivedSourceProject.INCLUDED)).lines()
            .takeWhile(value -> !value.equals(sentence))
            .count() + 1;
    }

    static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }
}
