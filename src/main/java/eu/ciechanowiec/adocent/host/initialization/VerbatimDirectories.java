package eu.ciechanowiec.adocent.host.initialization;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.SettingDefinition;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The directories of archived sources a project keeps exactly as it obtained them.
 *
 * <p>An export of a website or a software package repeats files under several names by its own design.
 * Removing one of them would change the evidence, so the files of such a directory, and of every
 * directory below it, are not compared with each other. The setting is read before the complete
 * configuration is validated, so its value is held here to the schema that validates it later.
 *
 * @param paths the named directories, absolute and free of symbolic links
 */
record VerbatimDirectories(List<Path> paths) {

    private static final String SECTION = "sources";

    private static final String KEY = "verbatimDirectories";

    private static final SettingDefinition DEFINITION = new SettingDefinition(SECTION, KEY);

    private static final Schema SCHEMA = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(DEFINITION.schema().toString());

    VerbatimDirectories {
        paths = List.copyOf(paths);
    }

    /**
     * Reads the directories the configuration file of a repository names.
     *
     * @param repository the writing project whose configuration file is read
     * @return the named directories, or none when the configuration file omits the setting
     * @throws FailedRunException when the setting breaks its schema, or names a path that is unsafe or
     *                            not a directory
     */
    static VerbatimDirectories in(ProjectRepository repository) {
        JsonNode entry = Optional.ofNullable(new ConfigurationFile(repository).parsed().get(SECTION))
            .map(section -> section.get(KEY))
            .orElseGet(DEFINITION::defaultValue);
        if (!SCHEMA.validate(entry).isEmpty()) {
            throw new FailedRunException(
                "The configuration setting sources.verbatimDirectories requires a list of unique paths "
                    + "of directories below .adocent/resources/sources"
            );
        }
        return new VerbatimDirectories(
            entry.valueStream().map(JsonNode::asString).map(relative -> directory(repository, relative)).toList()
        );
    }

    private static Path directory(ProjectRepository repository, String relative) {
        Path path = repository.required(repository.root().resolve(relative)).value();
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new FailedRunException(
                ("The configuration setting sources.verbatimDirectories names %s, which is not a directory. "
                    + "Correct the path or remove it from the setting").formatted(relative)
            );
        }
        return path;
    }

    /**
     * Says whether a directory is one of the named ones or lies below one of them.
     *
     * @param directory the directory to look for, absolute and normalized
     * @return whether its files stay as they were obtained
     */
    boolean hold(Path directory) {
        return this.paths().stream().anyMatch(directory::startsWith);
    }
}
