package eu.ciechanowiec.adocent.cli.project;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * A committed writing project whose document cites one archived source, in either language, which the
 * command tests of many rules start from.
 */
@UtilityClass
public final class ArchivedSourceProject {

    /**
     * The archived source the document cites.
     */
    public static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    /**
     * The bibliography entry the document includes.
     */
    public static final String INCLUDED = "bibliography/entry.adoc";

    /**
     * The bytes of the archived source, which the document also quotes.
     */
    public static final String BYTES = "The gate is open.";

    @SneakyThrows
    public static CommandRun prepared(Path root, String language) {
        GitCommand git = new GitCommand(root);
        git.said("init", "-q");
        CommandRun run = new CommandRun(root).initialized();
        run.configured("document:\n  about: |-\n" + about(language).indent(4) + "rules: {}\n");
        Files.writeString(root.resolve(".adocent/vocabulary.txt"), "Sources\n");
        Files.writeString(root.resolve(ARCHIVE), BYTES);
        Files.createDirectories(root.resolve("bibliography"));
        Files.writeString(
            root.resolve(INCLUDED), new SourceNotation(language).fields(
                new SourceNotation(language).citation(text(language))
            )
        );
        run.document(document(language), "include::../bibliography/entry.adoc[]\n");
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the archive");
        return run;
    }

    /*
     * A test that wraps a passage over source lines to see how another rule reads across the break
     * turns off the rule that reports the break itself.
     */
    public static void allowingLineBreaks(CommandRun run, String language) {
        run.configured(
            "document:\n  about: |-\n" + about(language).indent(4) + "rules:\n  Markup.ParagraphLineBreak: off\n"
        );
    }

    public static String document(String language) {
        return "documents/notes.%s.adoc".formatted(language);
    }

    private static String text(String language) {
        BuiltInDefaults defaults = new BuiltInDefaults();
        String title = "pl".equals(language) ? "Notatki" : "Notes";
        String claim = "pl".equals(language) ? "Brama jest otwarta." : BYTES;
        return "= %s%n%s%n%n%s%n%n%sfootnote:gate[<<record>>, line 1: \"+%s+\".]%n%n".formatted(
            title, fragment(defaults, "header") + "\n:lang: " + language, fragment(defaults, "htmlPreamble"), claim,
            BYTES
        )
            + about(language) + "\n\n[[sources]]\n== " + ("pl".equals(language) ? "Źródła" : "Sources") + "\n\n"
            + entry()
            + "\n" + fragment(defaults, "htmlFooter") + "\n";
    }

    private static String entry() {
        return """
            . [[record,Record]]_Record_
            [horizontal.source-fields]
            Title:: Record
            Type:: Report
            Archived as:: `%s`
            SHA-256:: `+%s+`
            """.formatted(ARCHIVE, digest());
    }

    private static String about(String language) {
        return "pl".equals(language)
            ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
    }

    public static int fieldLine(String original, String key) {
        String english = new SourceNotation("en").field(key) + "::";
        String polish = new SourceNotation("pl").field(key) + "::";
        return original.lines().takeWhile(line -> !line.startsWith(english) && !line.startsWith(polish)).toList().size()
            + 1;
    }

    private static String fragment(BuiltInDefaults defaults, String name) {
        return defaults.fragment(name).orElseThrow();
    }

    @SneakyThrows
    public static String digest() {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(BYTES.getBytes(StandardCharsets.UTF_8))
        );
    }
}
