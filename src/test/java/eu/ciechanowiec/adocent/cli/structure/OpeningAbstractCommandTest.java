package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * The default pipeline reports a marked abstract that follows body prose, in the included file that
 * wrote it, and accepts the same abstract where it opens the document.
 */
class OpeningAbstractCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Structure.AbstractPosition";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The gate is open.footnote|The note describes when the park gate opens.",
            "pl|Brama jest otwarta.footnote|Notatka opisuje, kiedy brama parku się otwiera."
        }
    )
    @SneakyThrows
    void acceptsTheOpeningAbstractAndReportsItAfterTheClaim(
        String language, String claim, String summary, @TempDir Path root
    ) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String block = "[abstract]\n" + summary + "\n\n";
        int opening = original.indexOf(claim);
        Files.writeString(input, original.substring(0, opening) + block + original.substring(opening));
        assertEquals(List.of(), LintAnswer.findings(run, language));
        int closing = original.indexOf('\n', opening) + 2;
        String late = original.substring(0, closing) + block + original.substring(closing);
        Files.writeString(input, late);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of(RULE), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(late.lines().takeWhile(line -> !line.equals(summary)).count() + 1, finding.get("line").asLong());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(
            "en".equals(language)
                ? "A marked abstract opens the document, but a section heading, paragraph, list or earlier marked "
                    + "abstract comes before it"
                : "Oznaczone streszczenie otwiera dokument, ale przed nim stoi nagłówek sekcji, akapit, lista albo "
                    + "wcześniejsze oznaczone streszczenie",
            finding.get("message").asString()
        );
        Files.writeString(input, original);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }
}
