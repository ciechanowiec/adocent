package eu.ciechanowiec.adocent.cli.project;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.Outcome;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * An archived-source project whose description holds one chosen sentence, for tests of the rules that
 * read a sentence.
 */
@UtilityClass
public final class SentenceProject {

    private static final Pattern WRAPPED = Pattern.compile("[^\n]\n[^\n]");

    @SneakyThrows
    public static CommandRun prepared(Path root, String language, String sentence) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String previous = "pl".equals(language) ? "Ten opis dotyczy bramy." : "The note describes the gate.";
        Path input = root.resolve(ArchivedSourceProject.INCLUDED);
        Files.writeString(input, Files.readString(input).replace(previous, sentence));
        configured(run, language, sentence);
        return run;
    }

    /*
     * Lints an English sentence that a suppression comment naming the rule precedes in the included entry,
     * while the configured description keeps the sentence alone.
     */
    @SneakyThrows
    public static Outcome suppressedLint(Path root, String rule) {
        String sentence = "The gate is open.";
        CommandRun run = prepared(root, "en", sentence);
        Path input = root.resolve(ArchivedSourceProject.INCLUDED);
        Files.writeString(
            input, Files.readString(input).replace(sentence, "// adocent-disable-next-line " + rule + "\n" + sentence)
        );
        return run.perform("lint", ArchivedSourceProject.document("en"));
    }

    /*
     * A sentence written over two source lines tests how another rule reads across the break, so the
     * rule that reports the break itself is turned off for it.
     */
    public static void configured(CommandRun run, String language, String sentence) {
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        String rules = WRAPPED.matcher(sentence).find() ? "rules:\n  Markup.ParagraphLineBreak: off\n" : "rules: {}\n";
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + rules);
    }
}
