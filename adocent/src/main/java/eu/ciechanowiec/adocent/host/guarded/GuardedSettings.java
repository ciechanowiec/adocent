package eu.ciechanowiec.adocent.host.guarded;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * The settings every adocent project has for its documents and for the files adocent keeps.
 *
 * <p>The catalog names representative paths and the values each needs, and the program that applies the
 * settings is asked what those paths have. A project can therefore write the settings in its own words
 * and set anything for its other files. A path no line covers is given the lines the catalog holds, all
 * of them, because a later line decides over an earlier one and a part alone could undo another.
 *
 * @param repository the project whose settings are read
 * @param path       the path of the file, relative to the project root
 * @param reader     what reads the settings in force
 */
public record GuardedSettings(ProjectRepository repository, String path, SettingReader reader) implements GuardedFile {

    /**
     * Gives the attributes Git stores and checks files out by.
     *
     * @param repository the project whose attributes are read
     * @param git        the Git that reads them
     * @return the guarded attributes
     */
    public static GuardedFile attributes(ProjectRepository repository, GitProgram git) {
        return new GuardedSettings(repository, ".gitattributes", new GitAttributes(repository, git));
    }

    /**
     * Gives the settings editors write files with.
     *
     * @param repository the project whose settings are read
     * @return the guarded settings
     */
    public static GuardedFile editor(ProjectRepository repository) {
        return new GuardedSettings(repository, ".editorconfig", new EditorSettings(repository));
    }

    /**
     * Reads the settings, so that a file that cannot be read stops the run before it writes. Whether another
     * file overrides an addition shows only once the lines are written, and the run is then undone.
     */
    @Override
    public void attainable() {
        this.unmet();
    }

    /**
     * Adds the lines of the catalog when a path lacks a setting, in a file of their own where the project
     * has none.
     *
     * @param file the file at the project root
     * @return how the file changed
     * @throws FailedRunException when another file overrides what was written
     */
    @Override
    public Synchronization.Change ensured(SafePath file) {
        if (this.unmet().isEmpty()) {
            return Synchronization.Change.UNCHANGED;
        }
        boolean existing = Files.exists(file.value());
        new AppendedLines(this.addition()).addedTo(this.repository(), file, this.path());
        this.settled();
        return existing ? Synchronization.Change.UPDATED : Synchronization.Change.CREATED;
    }

    private void settled() {
        this.unmet().ifPresent(
            unmet -> {
                throw new FailedRunException(
                    ("%s sets what an adocent project needs, but %s, because another file decides over it. Remove "
                        + "that setting from the file that holds it").formatted(this.path(), unmet)
                );
            }
        );
    }

    @Override
    public void verified() {
        this.unmet().ifPresent(
            unmet -> {
                throw new FailedRunException(
                    "The file %s lacks a setting of an adocent project: %s. %s".formatted(
                        this.path(), unmet, this.repository().remedy()
                    )
                );
            }
        );
    }

    private Optional<String> unmet() {
        List<RequiredSetting> required = this.required();
        Map<RequiredSetting, String> values = this.reader().values(required);
        return required.stream()
            .filter(setting -> !setting.metBy(values.getOrDefault(setting, SettingReader.UNSPECIFIED)))
            .map(setting -> setting.unmetBy(values.getOrDefault(setting, SettingReader.UNSPECIFIED)))
            .findFirst();
    }

    private List<String> addition() {
        return strings(this.catalog().get("addition"));
    }

    private List<RequiredSetting> required() {
        return this.catalog().get("requirements").valueStream().flatMap(GuardedSettings::required)
            .filter(setting -> this.governs(setting.path())).toList();
    }

    private static Stream<RequiredSetting> required(JsonNode requirement) {
        return strings(requirement.get("examples")).stream().flatMap(
            example -> requirement.get("settings").propertyStream().map(
                setting -> new RequiredSetting(example, setting.getKey(), strings(setting.getValue()))
            )
        );
    }

    /*
     * A path through a link, or into a project or a repository of its own, is governed by files that say
     * nothing about the documents of this project.
     */
    private boolean governs(String example) {
        Path file = this.repository().root().resolve(example);
        return this.repository().verified(file).isPresent()
            && ProjectRepository.discoveredFrom(file)
                .equals(ProjectRepository.discoveredFrom(this.repository().root()));
    }

    private JsonNode catalog() {
        return new CarriedJson("project-files").parsed().get("guardedSettings").valueStream()
            .filter(entry -> this.path().equals(entry.get("path").asString()))
            .findFirst().orElseThrow();
    }

    private static List<String> strings(JsonNode values) {
        return values.valueStream().map(JsonNode::asString).toList();
    }
}
