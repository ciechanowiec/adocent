package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.NativeRecords;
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
 * @param root     the directory the document is written into
 * @param language the document language exercised by the scenario
 */
public record SourceWorkspace(Path root, Language language) {

    private static final String NAME = "sources.adoc";

    public SourceWorkspace(Path root) {
        this(root, Language.ENGLISH);
    }

    /**
     * Parses one document and gives the reading the source rules read it through.
     *
     * @param text the document to read
     * @return the reading of that document in this directory
     */
    @SneakyThrows
    public SourceReading reading(CharSequence text) {
        Path file = this.root().resolve(NAME);
        Files.writeString(file, new NativeRecords(this.language()).text(text));
        ProjectRepository repository = new ProjectRepository(this.root());
        ParsedDocument document = new DocumentParse(
            repository, repository.required(file), this.language()
        ).parsed();
        return new SourceReading(document, repository);
    }
}
