package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;

/**
 * A directory one document is written into and the source rules read it from.
 *
 * <p>The reading the source rules share answers about entries the fixture corpus has no room for: an
 * entry of a class other than the archived one, a field written without the marks that keep it
 * monospaced, and a field an entry does not write at all. The document is written from here so that
 * the reading is asked about entries as they stand rather than about entries a rule let through.
 *
 * @param root the directory the document is written into
 */
record SourceWorkspace(Path root) {

    private static final String NAME = "sources.adoc";

    /**
     * Parses one document and gives the reading the source rules read it through.
     *
     * @param text the document to read
     * @return the reading of that document in this directory
     */
    @SneakyThrows
    SourceReading reading(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument document = new DocumentParse(
            repository, repository.required(file), Language.ENGLISH
        ).parsed();
        return new SourceReading(document, repository);
    }
}
