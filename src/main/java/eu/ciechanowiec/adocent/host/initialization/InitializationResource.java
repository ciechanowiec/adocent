package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.host.synchronization.StagedWrite;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * A project file supplied by a bundled resource.
 *
 * <p>The templates live under {@code initialization/}.
 *
 * <p>The resource is the authority on what a controlled file holds, so it can both write itself into
 * the project repository and say whether a file there still matches it. Writing is a staged write, so
 * a reader never sees a half-written file.
 *
 * <p>A file that changes the meaning of the directory it sits in, such as the Git attributes or the
 * editor configuration, is stored under an added {@code .asset} suffix. Stored under its own name, it
 * would govern the source directory of adocent that carries it rather than only the project it is
 * written into. The files of an agent skill are stored the same way, because an agent discovers a
 * skill by its directory and would otherwise load the bundled copy as a skill of adocent itself.
 *
 * @param path the path of the file the resource supplies, relative to the project repository root
 */
record InitializationResource(String path) {

    private static final String ROOT = "/initialization/";

    private static final String STORED_SUFFIX = ".asset";

    private static final Set<String> STORED_APART = Set.of(".gitattributes", ".editorconfig");

    private static final List<String> SKILL_DIRECTORIES = List.of(".agents/", ".claude/");

    void copiedTo(ProjectRepository repository, SafePath target) {
        new StagedWrite(repository, target).written(this.content(), this.path());
    }

    boolean matches(Path target) {
        return Files.isRegularFile(target) && this.sameBytesAs(target);
    }

    private boolean sameBytesAs(Path target) {
        try {
            return Arrays.equals(this.content(), Files.readAllBytes(target));
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(this.path()), exception);
        }
    }

    private byte[] content() {
        return new CarriedResource(ROOT + this.stored()).bytes();
    }

    private String stored() {
        String name = this.path().substring(this.path().lastIndexOf('/') + 1);
        boolean apart = STORED_APART.contains(name) || SKILL_DIRECTORIES.stream().anyMatch(this.path()::startsWith);
        return apart ? this.path() + STORED_SUFFIX : this.path();
    }
}
