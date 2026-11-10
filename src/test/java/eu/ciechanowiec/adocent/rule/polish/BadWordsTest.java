package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A file included into a Polish document is read at the lines it was written at, so "w sumie" before
 * an amount gives a total there exactly as in the document itself. The rule applies to Polish only,
 * and its English fixture shows that an English document raises nothing.
 */
class BadWordsTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Pula ma w sumie około 40 połączeń.|0",
            "W sumie 12 osób zgłosiło ten błąd.|0",
            "W sumie ten parametr nie ma znaczenia.|1",
            "Pula ma w sumie około czterdziestu połączeń.|1"
        }
    )
    @SneakyThrows
    void readsAnIncludedFileAtTheLinesItWasWrittenAt(String line, int reported) {
        Files.writeString(this.root.resolve("czesc.adoc"), "Część zaczyna się tutaj.\n\n" + line + "\n");
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(
            new BadWords(), "Wstęp.\n\ninclude::czesc.adoc[]"
        );
        assertEquals(reported, found.size(), line);
        found.forEach(finding -> assertEquals(Path.of("czesc.adoc"), finding.span().path().getFileName(), line));
    }
}
