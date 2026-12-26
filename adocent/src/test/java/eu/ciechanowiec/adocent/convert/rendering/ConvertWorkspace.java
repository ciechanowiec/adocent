package eu.ciechanowiec.adocent.convert.rendering;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import lombok.SneakyThrows;

/**
 * A repository one document is written into and converted in.
 *
 * <p>A conversion reads a document as a file of a project repository rather than as a text, so the
 * directory carries the marker of one and every path a test hands over has passed project path
 * safety, exactly as a path reaching a conversion from the command line has.
 *
 * @param root the directory the document is written into
 */
public record ConvertWorkspace(Path root) {

    private static final String NAME = "document.adoc";

    private static final String NOTHING = "{}";

    private static final String MARKER = ".git";

    private static final String CARRIED = "/convert/";

    private static final Path CONFIGURATION = Path.of(".adocent", "adocent.yaml");

    /**
     * Makes the directory a project repository holding a configuration file.
     *
     * <p>A conversion reads the configuration of the repository it runs in, and a configuration file
     * declares the adocent it is written for, so the directory carries one declaring the running
     * adocent. A caller that staged its own configuration first keeps it, because that file is what
     * such a caller is reading the conversion over.
     *
     * @param root the directory the document is written into
     * @return the workspace the conversions are run in
     */
    @SneakyThrows
    public static ConvertWorkspace at(Path root) {
        Files.createDirectories(root.resolve(MARKER));
        Path configuration = root.resolve(CONFIGURATION);
        Files.createDirectories(configuration.getParent());
        if (!Files.exists(configuration)) {
            Files.writeString(configuration, "version: " + new JarVersion().reported() + "\n");
        }
        return new ConvertWorkspace(root);
    }

    public ProjectRepository repository() {
        return new ProjectRepository(this.root());
    }

    /**
     * Writes the document a conversion reads.
     *
     * @param text the document to write
     * @return the path of it, as a conversion is handed one
     */
    public SafePath written(CharSequence text) {
        return this.written(NAME, text);
    }

    /**
     * Writes one file of the repository.
     *
     * @param name the path of the file, relative to the repository
     * @param text the content to write
     * @return the path of it, as a conversion is handed one
     */
    @SneakyThrows
    public SafePath written(String name, CharSequence text) {
        Path file = this.root().resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        return this.repository().required(file);
    }

    /**
     * Copies a file kept beside the tests into the repository, under the name it is kept under.
     *
     * @param resource the name of the file, as it is kept beside the tests
     * @return the path of the copy, as a conversion is handed one
     */
    public SafePath carried(String resource) {
        return this.repository().required(copied(resource, this.root().resolve(resource)));
    }

    /**
     * Copies a file kept beside the tests to a place of its own, outside any repository.
     *
     * @param resource the name of the file, as it is kept beside the tests
     * @param target   the path to write the copy to
     * @return the path of the copy
     */
    @SneakyThrows
    public static Path copied(String resource, Path target) {
        try (InputStream stream = ConvertWorkspace.class.getResourceAsStream(CARRIED + resource)) {
            Files.write(target, Objects.requireNonNull(stream).readAllBytes());
        }
        return target;
    }

    /**
     * Carries the complete source-record example and the unchanged archive it identifies.
     *
     * @return the AsciiDoc source containing the record and its presentation counterparts
     */
    public SafePath sourceRecord() {
        this.written(".adocent/resources/sources/record.txt", "The gate is open.");
        return this.carried("source-record.adoc");
    }

    public ParsedDocument parsed(SafePath document) {
        return new DocumentParse(this.repository(), document, Language.ENGLISH).parsed();
    }

    /**
     * Gives the conversion resources of a project that configured none of its own.
     *
     * @return the resources the adocent archive carries
     */
    public ConversionResources resources() {
        return this.resources(NOTHING);
    }

    /**
     * Gives the conversion resources of a project under one configuration file.
     *
     * @param yaml the configuration file the run reads
     * @return the resources the run is styled by
     */
    public ConversionResources resources(String yaml) {
        return new ConversionResources(
            this.repository(), new ConfiguredConversion(new YamlText(yaml).parsed())
        );
    }
}
