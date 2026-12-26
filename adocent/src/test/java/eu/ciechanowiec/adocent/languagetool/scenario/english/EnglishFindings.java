package eu.ciechanowiec.adocent.languagetool.scenario.english;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;

/**
 * The findings one LanguageTool rule raises over English prose written into a workspace.
 *
 * <p>The tests about one grammar boundary each write a passage under a title, or a whole document,
 * parse it as an English document with no project vocabulary, and count what a single rule raises over it. The
 * writing and the parsing are the same in every one of them, so they are done here once.
 *
 * @param workspace the directory the document is written into
 * @param rule      the rule whose findings are counted
 */
public record EnglishFindings(Path workspace, RuleId rule) {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String FILE = "README.adoc";

    /**
     * Counts the findings the rule raises over the passage.
     *
     * @param prose the passage, written under a title
     * @return how many findings the rule raised
     */
    public long count(String prose) {
        return this.countWhole("= Title%n%n%s".formatted(prose));
    }

    /**
     * Counts the findings the rule raises over a whole document, which writes its own title.
     *
     * @param document the document
     * @return how many findings the rule raised
     */
    public long countWhole(String document) {
        return new LanguageToolCheck(this.parsed(document), NOTHING)
            .raised()
            .stream()
            .filter(finding -> this.rule().equals(finding.rule()))
            .count();
    }

    @SneakyThrows
    private ParsedDocument parsed(String document) {
        Path input = this.workspace().resolve(FILE);
        Files.writeString(input, document);
        ProjectRepository repository = new ProjectRepository(this.workspace());
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
