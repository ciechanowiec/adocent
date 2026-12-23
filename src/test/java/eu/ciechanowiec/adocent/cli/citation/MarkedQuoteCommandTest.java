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
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A complete lint compares the words of a quote marked with its language with the archived source.
 */
class MarkedQuoteCommandTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '`',
        value = {
            "en | Brama \"tutaj\" jest otwarta; szlaban + 1 | Brama jest otwarta; szlaban + 1",
            "pl | The \"main\" gate is open; barrier + 1    | The gate is open; barrier + 1"
        }
    )
    @SneakyThrows
    void comparesOnlyTheQuotedWordsWithTheSource(
        String language, String wording, String other, @TempDir Path root
    ) {
        String role = "pl".equals(language) ? "[.lang-en]" : "[.lang-pl]";
        String quote = "\"" + role + "#+" + wording + "+#\"";
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(ArchivedSourceProject.INCLUDED);
        String cited = archived(root, wording);
        Files.writeString(input, cited.formatted(quote));
        assertEquals(List.of(), rules(run, language));
        Files.writeString(input, cited.formatted(quote.replace(wording, other)));
        assertEquals(List.of("Source.QuoteFound"), rules(run, language));
        Files.writeString(input, cited.formatted("\"+" + role + "#" + wording + "#+\""));
        assertEquals(List.of("Citation.QuoteDelimiters"), rules(run, language));
    }

    /*
     * Commits the wording as the archived source and gives the document citing it, with the place of
     * the quote left open.
     */
    @SneakyThrows
    private static String archived(Path root, String wording) {
        Files.writeString(root.resolve(ArchivedSourceProject.ARCHIVE), wording);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record the wording in another language");
        return Files.readString(root.resolve(ArchivedSourceProject.INCLUDED)).replace("%", "%%")
            .replace(ArchivedSourceProject.digest(), digest(wording))
            .replace("\"+" + ArchivedSourceProject.BYTES + "+\"", "%s");
    }

    private static List<String> rules(CommandRun run, String language) {
        return LintAnswer.findings(run, language).stream().map(finding -> finding.get("rule").asString()).toList();
    }

    @SneakyThrows
    private static String digest(String text) {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))
        );
    }
}
