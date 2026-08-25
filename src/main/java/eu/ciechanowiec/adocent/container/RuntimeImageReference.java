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
     */
    public Optional<RuntimeImage> compiled() {
        return new CarriedResource(this.resource()).textIfCarried()
            .map(String::strip)
            .filter(reference -> !reference.isEmpty())
            .map(RuntimeImage::new);
    }

    /**
     * Gives the side of the container boundary this copy of the JAR runs on.
     *
     * @return the execution mode the carried reference selects
     */
    public ExecutionMode mode() {
        return this.compiled().isPresent() ? ExecutionMode.HOST : ExecutionMode.IN_CONTAINER;
    }
}
