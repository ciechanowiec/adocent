package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Technical slash tokens retain their identity without becoming words of the surrounding grammar.
 */
class SlashTechnicalTokenTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/slash-tokens/passing.csv", numLinesToSkip = 1)
    void acceptsTechnicalTokensWithoutAnyLanguageToolFinding(Language language, String body) {
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/slash-tokens/failing.csv", numLinesToSkip = 1)
    void preservesSurroundingErrorsAtTheirOriginalColumns(
        Language language, String body, String rule, String marked
    ) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        assertEquals(rule, finding.rule().name());
        assertEquals(body.indexOf(marked) + 1, finding.finding().span().startColumn());
        assertEquals(body.indexOf(marked) + marked.length(), finding.finding().span().endColumn());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void preservesIncludedFileLocations(Language language) {
        String body = this.misspelled(language);
        Files.writeString(this.root.resolve("part.adoc"), body + "\n");
        List<LanguageToolFinding> findings = this.findings(language, "include::part.adoc[]");
        assertEquals(1, findings.size(), findings.toString());
        SourceSpan span = findings.getFirst().finding().span();
        assertEquals(Path.of("part.adoc"), span.path());
        assertEquals(1, span.startLine());
        assertEquals(body.indexOf(this.error(language)) + 1, span.startColumn());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void retainsTheExistingWholeSentenceLocationForWrappedProse(Language language) {
        String body = this.misspelled(language).replace("CI/CD ", "CI/CD\n");
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        SourceSpan span = findings.getFirst().finding().span();
        assertEquals(3, span.startLine());
        assertEquals(1, span.startColumn());
        assertEquals(4, span.endLine());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void retainsTheOriginalTokenInARepetitionFinding(Language language) {
        String body = language == Language.POLISH ? "Kontrole w CI/CD CI/CD blokują zmiany."
            : "Checks in CI/CD CI/CD block changes.";
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        assertTrue(finding.rule().name().contains("REPEAT"), finding.toString());
        assertFalse(finding.finding().message().contains("Q0000"));
        assertEquals("CI/CD", finding.finding().replacement().orElseThrow());
    }

    @Test
    void retainsTheExistingSpellingPolicyForBareCapitals() {
        assertTrue(
            this.findings(Language.ENGLISH, "The ZQRTEXY protocol carries requests.").stream()
                .anyMatch(finding -> "MORFOLOGIK_RULE_EN_US".equals(finding.rule().name()))
        );
    }

    private String misspelled(Language language) {
        return language == Language.POLISH ? "Automatyczne kontrole w CI/CD blokują błendne zmiany."
            : "Automated checks in CI/CD block teh changes.";
    }

    private String error(Language language) {
        return language == Language.POLISH ? "błendne" : "teh";
    }

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= " + (language == Language.POLISH ? "Notatki" : "Notes") + "\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), language).parsed(), new Vocabulary(Set.of())
        ).raised();
    }
}
