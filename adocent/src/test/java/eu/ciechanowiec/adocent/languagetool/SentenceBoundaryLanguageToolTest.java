package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Grammar rules receive separate sentences while still reporting a genuine missing clause separator.
 */
class SentenceBoundaryLanguageToolTest {

    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/clauses.csv")
    @SneakyThrows
    void checksVerbSeparationOnlyWithinTheActualSentence(
        String written, boolean expected, @TempDir Path workspace
    ) {
        Path input = workspace.resolve("README.pl.adoc");
        Files.writeString(input, "= Dokument\n\n" + written + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        RuleId clauses = RuleId.of("LanguageTool", "ZDANIA_ZLOZONE");
        List<LanguageToolFinding> raised = new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised();
        assertEquals(expected, raised.stream().anyMatch(finding -> clauses.equals(finding.rule())));
    }
}
