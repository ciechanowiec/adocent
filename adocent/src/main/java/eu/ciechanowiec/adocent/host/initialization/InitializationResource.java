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

/**
 * A project file supplied by a bundled resource.
 *
 * <p>The templates live under {@code initialization/}.
 *
 * <p>The resource is the authority on what a controlled file holds, so it can both write itself into
 * the project repository and say whether a file there still matches it. Writing is a staged write, so
 * a reader never sees a half-written file.
 *
 * <p>The files of an agent skill are stored under an added {@code .asset} suffix, because an agent
 * discovers a skill by its directory and would otherwise load the bundled copy as a skill of adocent
 * itself. The starter document is stored under the suffix too, because a search for every
 * {@code README.adoc} of a repository would otherwise take it for a document of adocent.
 *
 * @param path the path of the file the resource supplies, relative to the project repository root
 */
record InitializationResource(String path) {

    private static final String ROOT = "/initialization/";

    private static final String STORED_SUFFIX = ".asset";

    private static final String SKILL_DIRECTORY = ".agents/";

    private static final String STARTER = "README.adoc";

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
        boolean suffixed = this.path().startsWith(SKILL_DIRECTORY) || STARTER.equals(this.path());
        return suffixed ? this.path() + STORED_SUFFIX : this.path();
    }
}
