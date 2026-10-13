package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.JLanguageTool;
import org.languagetool.Languages;
import org.languagetool.rules.RuleMatch;

/**
 * Synthetic code spans preserve clause commas and independent punctuation findings in both languages.
 */
class CodeBoundaryRepetitionTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/code-boundary/passing.csv", numLinesToSkip = 1)
    void acceptsCorrectCommasBesideCodeSpans(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/code-boundary/failing.csv", numLinesToSkip = 1)
    void retainsRealCommaErrorsAtTheirOriginalColumns(Language language, String body, String rejected) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zapisano `, a ` w przykładzie.",
            "Moduł R4`, a `S7` działa poprawnie.",
            "Moduł `R4`, a `S7 działa poprawnie.",
            "Moduł \\`R4`, a `S7` działa poprawnie.",
            "Moduł ``R4`, a `S7` działa poprawnie.",
            "Moduł `R4`, a ``S7` działa poprawnie."
        }
    )
    @SneakyThrows
    void requiresTwoCompleteCodeSpansForThePolishException(String body) {
        JLanguageTool engine = new JLanguageTool(Languages.getLanguageForShortCode("pl"));
        List<RuleMatch> matches = engine.check(body).stream()
            .filter(match -> "PRZECINEK_A[2]".equals(match.getRule().getFullId())).toList();
        assertEquals(1, matches.size(), body);
        assertEquals(matches, matches.stream().filter(CodeBoundaryRepetition::keeps).toList(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Nie ma różnicy między `W5`, a `X8`.",
            "Nie ma różnicy pomiędzy ``W5``, a ``X8``.",
            "Między `W5`, a ``X8`` pozostało wolne miejsce.",
            "Pomiędzy ``W5``, a `X8` pozostało wolne miejsce."
        }
    )
    void retainsPolishCommaErrorsBetweenCodeItemsOfOnePrepositionalPhrase(String body) {
        assertEquals(1, this.findings(Language.POLISH, body).size(), body);
    }

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root.resolve("commas." + language.label() + ".adoc");
        Files.writeString(input, "= Commas\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        String rule = language == Language.POLISH ? "PRZECINEK_A" : "UNNECESSARY_COMMA";
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().name()))
            .toList();
    }
}
