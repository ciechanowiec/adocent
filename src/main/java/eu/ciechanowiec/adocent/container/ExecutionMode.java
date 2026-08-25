package eu.ciechanowiec.adocent.container;

/**
 * The side of the container boundary a run is on.
 *
 * <p>The two values are the whole of the choice. A run is on the host and starts a container, or it
 * is already inside the runtime image and does the work itself. Nothing else distinguishes them,
 * because the JAR is the same one either way.
 */
public enum ExecutionMode {

    /**
     * The run is on the host, so a container command starts the runtime image.
     */
    HOST,

    /**
     * The run is inside the runtime image, so a container command executes where it already is.
     */
    IN_CONTAINER
}
