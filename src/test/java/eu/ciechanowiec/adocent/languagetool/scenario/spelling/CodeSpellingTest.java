package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic code literals stay outside spelling while surrounding prose keeps its checks and locations.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CodeSpellingTest {

    private static final String MISSPELLED = "zzzxqq";

    private static final String ADDRESS = "``+https://example.test/script?id=qxqzv-101+``";

    private static final String HEADER = "= Sample\n\n";

    private final Language language;

    @TempDir
    private Path root;

    CodeSpellingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/code-wording/spans.csv", numLinesToSkip = 1)
    void keepsCompleteCodeSpansOutsideSpelling(String code) {
        assertEquals(List.of(), this.spelling(this.prose(code, "")));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/code-wording/spans.csv", numLinesToSkip = 1)
    void detectsRealMisspellingsBetweenTheCodeSpans(String code) {
        this.assertMisspelling(this.prose(code, MISSPELLED + " "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"%s. %s", "%s.\n%s"})
    void detectsRealMisspellingsBeforeTheCode(String layout) {
        this.assertMisspelling(layout.formatted(MISSPELLED, this.prose(ADDRESS, "")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"%s %s", "%s\n%s"})
    void detectsRealMisspellingsAfterTheCode(String layout) {
        this.assertMisspelling(layout.formatted(this.prose(ADDRESS, ""), MISSPELLED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"%sfootnote:[Evidence.]", "%sfootnote:note[Evidence.]footnote:note[]"})
    void preservesCodeAndProseBoundariesBesideAttachedFootnotes(String layout) {
        this.assertMisspelling(this.prose(layout.formatted(ADDRESS), MISSPELLED + " "));
    }

    private String prose(String code, String typo) {
        String template = this.language == Language.POLISH
            ? "Program pobiera %s i używa %s`qxqzv-1847`. Identyfikator `qxqzv-2759` wskazuje konto."
            : "The program loads %s and uses %s`qxqzv-1847`. Identifier `qxqzv-2759` selects the account.";
        return template.formatted(code, typo);
    }

    private void assertMisspelling(String body) {
        List<LanguageToolFinding> findings = this.spelling(body);
        assertEquals(1, findings.size(), findings.toString());
        int offset = body.indexOf(MISSPELLED);
        int line = Math.toIntExact(body.substring(0, offset).chars().filter(character -> character == '\n').count());
        int column = offset - body.lastIndexOf('\n', offset);
        SourceSpan span = findings.getFirst().finding().span();
        assertEquals(line + Math.toIntExact(HEADER.lines().count()) + 1, span.startLine());
        assertEquals(column, span.startColumn());
        assertEquals(column + MISSPELLED.length() - 1, span.endColumn());
    }

    @SneakyThrows
    private List<LanguageToolFinding> spelling(String body) {
        Path input = this.root.resolve("sample.adoc");
        Files.writeString(input, HEADER + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), this.language).parsed();
        String spelling = this.language == Language.POLISH ? "MORFOLOGIK_RULE_PL_PL" : "MORFOLOGIK_RULE_EN_US";
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> spelling.equals(finding.rule().name())).toList();
    }
}
