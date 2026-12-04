package eu.ciechanowiec.adocent.container;

import java.util.Optional;
import java.util.Set;

/**
 * The side of the container boundary a run is on, together with what it takes to cross.
 *
 * <p>A run on the host carries a runtime image reference and can therefore cross: a container command
 * is performed by the copy of adocent inside that image. A run inside the image carries no reference
 * and has nowhere to cross to, so the same command is performed where it already is. Reading the
 * reference is the whole of the decision, which is why nothing here consults the environment, the
 * configuration file, or the presence of a Docker daemon.
 *
 * <p>A command crosses for what it needs and this side does not supply. The side is read from the
 * reference, and what it supplies is read from the side, so the decision stays a reading of the
 * reference while being stated in the terms a command states its needs in.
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
     * Gives the invocation that crosses into the runtime image for a command with the given needs.
     *
     * <p>A command needing nothing this side does not supply is performed here, and the reference is
     * then never asked for the image it names. That keeps a copy built outside a release, whose
     * reference names no image, answering every command it can perform without one.
     *
     * @param needs what the command needs from where it runs
     * @return the Docker invocation that supplies what this side lacks, or an empty result when this
     *         side supplies all of it
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the command has to cross and the
     *                                                         carried reference names no image
     *                                                         adocent can start
     */
    public Optional<DockerInvocation> crossingFor(Set<RuntimeSupply> needs) {
        return this.reference().mode().supplied().containsAll(needs) ? Optional.empty() : this.crossing();
    }

    /**
     * Gives the invocation that crosses into the runtime image.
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
