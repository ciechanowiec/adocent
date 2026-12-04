package eu.ciechanowiec.adocent.container;

import java.util.EnumSet;
import java.util.Set;

/**
 * The side of the container boundary a run is on, together with what that side supplies.
 *
 * <p>The two values are the whole of the choice today. A run is on the host and starts a container,
 * or it is already inside the runtime image and does the work itself. Nothing else distinguishes
 * them, because the JAR is the same one either way. What each side supplies is what decides whether
 * a command crosses, so a copy of adocent that comes to supply part of what the image supplies is a
 * further value here rather than a further question asked somewhere else.
 */
public enum ExecutionMode {

    /**
     * The run is on the host, which supplies nothing a container command needs, so every container
     * command starts the runtime image.
     */
    HOST,

    /**
     * The run is inside the runtime image, which supplies everything, so a container command executes
     * where it already is.
     */
    IN_CONTAINER;

    /**
     * Gives what a run on this side supplies to the command it performs.
     *
     * @return the supplies of this side
     */
    public Set<RuntimeSupply> supplied() {
        return switch (this) {
            case HOST -> Set.of();
            case IN_CONTAINER -> Set.copyOf(EnumSet.allOf(RuntimeSupply.class));
        };
    }
}
