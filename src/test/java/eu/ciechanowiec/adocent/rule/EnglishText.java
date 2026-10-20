package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;

/**
 * An English document written around one body of text and read by one rule.
 *
 * <p>Focused examples complement the paired fixture corpus with accepted English wording that
 * shares words with the defect, as {@link PolishText} does for Polish.
 *
 * @param root the directory the document is written to
 */
public record EnglishText(Path root) {

    /**
     * Writes the body under a title, parses the document as English and runs the rule on it.
     *
     * @param check the rule that reads the document
     * @param body  the text below the title
     * @return the findings the rule raises
     */
    @SneakyThrows
    public List<Finding> checked(BuiltInCheck check, String body) {
        Path file = this.root().resolve("document.adoc");
        Files.writeString(file, "= Document\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
        return check.findings(parsed);
    }
}
