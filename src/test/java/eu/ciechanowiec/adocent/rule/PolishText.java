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
 * A Polish document written around one body of text and read by one rule.
 *
 * <p>The fixture corpus reads a rule that applies to both languages in English only, so the Polish
 * reading of such a rule is shown by tests that write a document of their own and parse it as
 * Polish.
 *
 * @param root the directory the document is written to
 */
public record PolishText(Path root) {

    /**
     * Writes the body under a title, parses the document as Polish and runs the rule on it.
     *
     * @param check the rule that reads the document
     * @param body  the text below the title
     * @return the findings the rule raises
     */
    @SneakyThrows
    public List<Finding> checked(BuiltInCheck check, String body) {
        Path file = this.root().resolve("dokument.pl.adoc");
        Files.writeString(file, "= Dokument\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
        return check.findings(parsed);
    }
}
