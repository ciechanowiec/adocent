package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;

/**
 * Real repository files for archive identity checks, including a document below the root.
 *
 * @param root the temporary repository root
 */
public record ArchiveWorkspace(Path root) {

    public static final String ARCHIVE = ".adocent/resources/sources/record.bin";

    public static final String EMPTY_DIGEST = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    public static final String WRONG_DIGEST = "0".repeat(64);

    static final String HEADING = "= Archive Notes\n\n[[sources]]\n== Sources\n\n";

    public static String entry(String name, String path, String digest) {
        return """
            . [[%s,Record]]_Record_
            [horizontal.source-fields]
            Title:: Record
            Type:: Report
            Archived as:: `%s`
            SHA-256:: `+%s+`

            """.formatted(name, path, digest);
    }

    @SneakyThrows
    public Path archive(String path, byte[] bytes) {
        Files.createDirectories(this.root());
        Path file = this.root().resolve(path).normalize();
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
        return file;
    }

    @SneakyThrows
    public SourceReading reading(String entries, Language language) {
        new GitCommand(this.root()).said("init", "-q");
        Path file = this.root().resolve("documents/notes.adoc");
        Files.createDirectories(file.getParent());
        Files.writeString(file, HEADING + entries);
        ProjectRepository repository = ProjectRepository.requiredAt(file);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new SourceReading(document, repository);
    }
}
