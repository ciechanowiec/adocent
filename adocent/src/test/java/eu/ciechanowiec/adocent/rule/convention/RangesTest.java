package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A date's internal hyphens do not replace the words that introduce a date interval.
 */
class RangesTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "from 2026-04-01 to 2026-04-30",
            "between 2026-04-01 and 2026-04-30",
            "from 2026-04-01T09:00 to 2026-04-01T12:00",
            "from 5 to 10",
            "from one to three hours",
            "from June to August 2028"
        }
    )
    void acceptsDateTokensAndRangesWrittenWithWords(String interval, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, interval));
    }

    @ParameterizedTest
    @ValueSource(strings = {"from 5-10", "between 5-10", "from 5 - 10", "from 2020-2025"})
    void retainsFindingsForNumericRanges(String interval, @TempDir Path workspace) {
        assertEquals(
            List.of("'%s' introduces a range with a word the dash already carries".formatted(interval)),
            messages(workspace, interval)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"from 5-10", "between 5-10"})
    void retainsANumericRangeBesideADate(String interval, @TempDir Path workspace) {
        assertEquals(
            List.of("'%s' introduces a range with a word the dash already carries".formatted(interval)),
            messages(workspace, "from 2026-04-01 to 2026-04-30, with values " + interval)
        );
    }

    @SneakyThrows
    private static List<String> messages(Path workspace, String interval) {
        Path input = workspace.resolve("schedule.adoc");
        Files.writeString(input, "= Schedule%n%nThe consultation runs %s.%n".formatted(interval));
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        return new Ranges().findings(document).stream().map(Finding::message).toList();
    }
}
