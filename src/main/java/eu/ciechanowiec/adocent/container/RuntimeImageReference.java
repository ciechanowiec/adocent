package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.Optional;

/**
 * The runtime image reference compiled into a copy of the adocent JAR, if that copy carries one.
 *
 * <p>The JAR the installer writes to the host carries the reference, and the copy the runtime image
 * carries at {@code /opt/adocent/adocent.jar} does not. That single difference is what tells a run
 * which side of the container boundary it is on, so the presence of this resource selects the
 * execution mode. Nothing outside the build can supply the reference: neither the configuration file
 * nor an environment variable is read here.
 *
 * @param resource the absolute path of the reference inside the JAR
 */
public record RuntimeImageReference(String resource) {

    private static final String COMPILED = "/container/runtime-image.txt";

    /**
     * Reads the reference from the path the build writes it to.
     */
    public RuntimeImageReference() {
        this(COMPILED);
    }

    /**
     * Gives the runtime image this copy of the JAR was built against.
     *
     * @return the runtime image, or an empty result when this copy carries no reference
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the carried reference names no
     *                                                         image adocent can start
     */
    public Optional<RuntimeImage> compiled() {
        return this.carried().map(RuntimeImage::new);
    }

    /**
     * Gives the runtime image this copy of the JAR can name to a reader.
     *
     * <p>Reporting a reference and running one are different questions. A copy built by neither a
     * release nor an installer carries a placeholder, which names no image and is therefore nothing
     * to report, while being asked to start it is a failure worth a diagnostic. This answers the
     * first question and {@link #compiled()} the second, so that a command merely naming the image
     * never fails over one a command starting it must refuse.
     *
     * @return the runtime image a run could start, or an empty result when this copy names none
     */
    public Optional<RuntimeImage> startable() {
        return this.carried().filter(RuntimeImage::startable).map(RuntimeImage::new);
    }

    /**
     * Gives the side of the container boundary this copy of the JAR runs on.
     *
     * <p>The side is read from whether the resource is carried at all, which is the one difference
     * the build makes between the two copies. What the carried reference happens to say is a question
     * for the run that crosses, not for the reading that decides whether to.
     *
     * @return the execution mode the carried reference selects
     */
    public ExecutionMode mode() {
        return this.carried().isPresent() ? ExecutionMode.HOST : ExecutionMode.IN_CONTAINER;
    }

    private Optional<String> carried() {
        return new CarriedResource(this.resource()).textIfCarried()
            .map(String::strip)
            .filter(reference -> !reference.isEmpty());
    }
}
