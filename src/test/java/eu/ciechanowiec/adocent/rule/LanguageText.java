package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;

/**
 * A document in one language written around one body of text and read by one rule.
 *
 * <p>Focused examples complement the paired fixture corpus: English ones with accepted wording that
 * shares words with the defect, and Polish ones with inflections and accepted wording that resembles
 * the defect. An English document is written as {@code document.adoc} under the title Document, and a
 * Polish one as {@code dokument.pl.adoc} under the title Dokument.
 *
 * @param root     the directory the document is written to
 * @param language the language the document is written and parsed in
 */
public record LanguageText(Path root, Language language) {

    /**
     * Writes the body under a title, parses the document in its language and runs the rule on it.
     *
     * @param check the rule that reads the document
     * @param body  the text below the title
     * @return the findings the rule raises
     */
    @SneakyThrows
    public List<Finding> checked(BuiltInCheck check, String body) {
        boolean english = this.language() == Language.ENGLISH;
        Path file = this.root().resolve(english ? "document.adoc" : "dokument.pl.adoc");
        Files.writeString(file, "= " + (english ? "Document" : "Dokument") + "\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), this.language()).parsed();
        return check.findings(parsed);
    }
}
