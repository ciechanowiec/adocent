package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The default pipeline accepts an ordinary note asking a direct question with a question mark and
 * reports the same question ending with a period, at the macro in the included file that wrote it.
 */
class NoteQuestionCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String SEPARATOR = "|";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The gate is open.footnote| The gate has posts.footnote:[Does the count include the corner posts?]",
            "pl|Brama jest otwarta.footnote| Brama ma słupki.footnote:[Czy liczba obejmuje słupki narożne?]"
        }
    )
    @SneakyThrows
    void acceptsTheQuestionMarkAndReportsThePeriod(String language, String claim, String sentence, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String line = original.lines().filter(text -> text.contains(claim)).findFirst().orElseThrow();
        Files.writeString(input, original.replace(line, line + sentence));
        assertEquals(List.of(), LintAnswer.findings(run, language));
        Files.writeString(input, original.replace(line, line + sentence.replace("?]", ".]")));
        List<String> reported = LintAnswer.findings(run, language).stream()
            .map(
                row -> String.join(
                    SEPARATOR, row.get("rule").asString(), row.get("path").asString(), row.get("line").asString(),
                    row.get("column").asString(), row.get("message").asString()
                )
            ).toList();
        long number = original.lines().takeWhile(text -> !text.contains(claim)).count() + 1;
        String expected = String.join(
            SEPARATOR, "Markup.FootnotePunctuation", INCLUDED, Long.toString(number),
            Integer.toString(line.length() + sentence.indexOf("footnote:[") + 1), WordingCatalog.carried().text(
                MarkupTextMessage.FOOTNOTE_QUESTION, "pl".equals(language) ? Language.POLISH : Language.ENGLISH
            )
        );
        assertEquals(List.of(expected), reported);
        Files.writeString(input, original);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }
}
