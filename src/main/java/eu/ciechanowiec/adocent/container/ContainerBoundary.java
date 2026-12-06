package eu.ciechanowiec.adocent.container;

import java.util.Optional;

/**
 * The side of the container boundary a run is on, together with what it takes to cross.
 *
 * <p>A run on the host carries a runtime image reference and can therefore cross: a command that
 * needs the tools only the image installs is performed by the copy of adocent inside that image. A
 * run inside the image carries no reference and has nowhere to cross to, so the same command is
 * performed where it already is. Reading the reference is the whole of the decision, which is why
 * nothing here consults the environment, the configuration file, or the presence of a Docker daemon.
 *
 * @param reference the runtime image reference this copy of the JAR carries
 * @param docker    the Docker command a host run calls
 * @param system    the host system a run on the host sits on
 */
public record ContainerBoundary(RuntimeImageReference reference, DockerCommand docker, HostSystem system) {

    /**
     * Reads the boundary the running process sits at.
     */
    public ContainerBoundary() {
        this(new RuntimeImageReference());
    }

    /**
     * Reads the boundary of a run carrying the given reference, taking the rest from the host.
     *
     * @param reference the runtime image reference this copy of the JAR carries
     */
    public ContainerBoundary(RuntimeImageReference reference) {
        this(reference, new DockerCommand(), HostSystem.current());
    }

    /**
     * Gives the invocation that crosses into the runtime image.
     *
     * <p>Only a command that needs the image asks, so a copy built outside a release, whose reference
     * names no image, goes on answering every command it can perform without one.
     *
     * @return the Docker invocation a host run makes, or an empty result when the run is already
     *         inside the image
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the carried reference names no
     *                                                         image adocent can start
     */
    public Optional<DockerInvocation> crossing() {
        return this.reference().compiled()
            .map(image -> new DockerInvocation(this.docker(), image, this.system()));
    }
}
