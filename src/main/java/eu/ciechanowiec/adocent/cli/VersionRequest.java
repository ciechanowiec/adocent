package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.RuntimeImage;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.host.JarVersion;

/**
 * Write the JAR version and the matching runtime image reference.
 *
 * <p>The two values are written as they are, one to a line, so that a script reading the output of a
 * newly installed launcher reads values rather than prose. The copy of adocent the runtime image
 * carries has no image left to name, and writes its version alone.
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
        this.image().compiled().map(RuntimeImage::reference).ifPresent(environment::write);
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return CommandGrammar.VERSION;
    }
}
