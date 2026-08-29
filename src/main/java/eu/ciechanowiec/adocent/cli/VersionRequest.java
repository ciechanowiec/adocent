package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.RuntimeImage;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.host.JarVersion;

/**
 * Write the JAR version and the matching runtime image reference.
 *
 * <p>The two values are written as they are, one to a line, so that a script reading the output of a
 * newly installed launcher reads values rather than prose. The copy of adocent the runtime image
 * carries has no image left to name, and writes its version alone. So does a copy carrying a
 * placeholder rather than the digest of a released or a locally built image: reporting the
 * placeholder would read as an image that exists.
 *
 * @param image the runtime image reference this copy of the JAR carries
 */
public record VersionRequest(RuntimeImageReference image) implements CommandRequest {

    /**
     * Reports on the reference the build compiled into this copy of the JAR.
     */
    public VersionRequest() {
        this(new RuntimeImageReference());
    }

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(new JarVersion().reported());
        this.image().startable().map(RuntimeImage::reference).ifPresent(environment::write);
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return CommandGrammar.VERSION;
    }

    /**
     * Reports on the JAR and the image it names, and so is asked nothing about the repository it was
     * run in.
     *
     * @return always {@code false}
     */
    @Override
    public boolean worksOnProjectRepository() {
        return false;
    }
}
