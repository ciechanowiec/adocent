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
import java.util.Locale;
import java.util.Set;
import lombok.SneakyThrows;

/**
 * The LanguageTool findings of one rule per language, raised against a one-paragraph document.
 *
 * @param root    the repository the document is written into
 * @param title   the title of the document, which also names its file
 * @param polish  the rule whose findings are read from a Polish document
 * @param english the rule whose findings are read from an English document
 */
record SingleRuleCheck(Path root, String title, String polish, String english) {

    /**
     * Writes the paragraph into a document of the language and reads the findings of its rule.
     *
     * @param language the language of the document
     * @param body     the paragraph
     * @return the findings of the rule of the language
     */
    @SneakyThrows
    List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root().resolve(
            "%s.%s.adoc".formatted(this.title().toLowerCase(Locale.ROOT), language.label())
        );
        Files.writeString(input, "= %s%n%n%s%n".formatted(this.title(), body));
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        String rule = language == Language.POLISH ? this.polish() : this.english();
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().name()))
            .toList();
    }

    /**
     * Asserts that the paragraph raises one finding, spanning exactly the rejected wording.
     *
     * @param language the language of the document
     * @param body     the paragraph
     * @param rejected the wording the finding spans
     */
    void assertSingleAt(Language language, String body, String rejected) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
    }
}
