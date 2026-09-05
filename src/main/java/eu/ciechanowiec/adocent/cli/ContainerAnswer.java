package eu.ciechanowiec.adocent.cli;

/**
 * What a container command answered with, on the host side of the boundary.
 *
 * <p>The exit code is the container's own and is never rewritten. What the container produced is the
 * machine answer of the command, which the request it belongs to shows the person who asked for it.
 *
 * @param code   the exit code the container returned
 * @param output the machine answer the container produced
 */
public record ContainerAnswer(int code, String output) {
}
