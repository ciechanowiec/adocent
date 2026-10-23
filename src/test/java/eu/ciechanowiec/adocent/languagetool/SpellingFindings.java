package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;

/**
 * The spelling findings LanguageTool raises over one line of prose written into a workspace.
 *
 * <p>The tests about the words a speller accepts each write one line under a title, parse it in
 * the language of the speller with no project vocabulary, and read which words the speller of that
 * language objects to. The writing and the parsing are the same in every one of them, so they are
 * done here once.
 *
 * @param root     the directory the document is written into
 * @param language the language the document is parsed in
 */
record SpellingFindings(Path root, Language language) {

    /**
     * Gives every spelling finding over the line, with the word it is raised on.
     *
     * @param body the line written under the title
     * @return the findings of the speller, in the order LanguageTool raises them
     */
    @SneakyThrows
    List<Spelled> raised(String body) {
        Path file = this.root().resolve("document.adoc");
        boolean polish = this.language() == Language.POLISH;
        String text = (polish ? "= Dokument" : "= Document") + "\n\n" + body + "\n";
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root());
        RuleId spelling = RuleId.of("LanguageTool", polish ? "MORFOLOGIK_RULE_PL_PL" : "MORFOLOGIK_RULE_EN_US");
        String line = text.lines().toList().get(2);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(file), this.language()).parsed(),
            new Vocabulary(Set.of())
        ).raised().stream()
            .filter(finding -> spelling.equals(finding.rule()))
            .map(LanguageToolFinding::finding)
            .map(finding -> Spelled.of(line, finding))
            .toList();
    }

    /**
     * One spelling finding and the word of the line it is raised on.
     *
     * @param word    the source text the finding spans
     * @param finding the finding itself
     */
    record Spelled(String word, Finding finding) {

        private static Spelled of(String line, Finding finding) {
            return new Spelled(line.substring(finding.span().startColumn() - 1, finding.span().endColumn()), finding);
        }
    }
}
