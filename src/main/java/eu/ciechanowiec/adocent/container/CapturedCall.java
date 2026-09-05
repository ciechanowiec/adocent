package eu.ciechanowiec.adocent.container;

/**
 * What a container run produced, reported, and returned.
 *
 * <p>The container is the one that ran the command, so all three belong to it and none of them is
 * invented on the host. What it produced is a machine answer the host renders for the person who
 * started the run, and what it reported is a diagnostic written by the copy of adocent inside the
 * image, which the host passes on rather than restates.
 *
 * @param code        the exit code the container returned
 * @param output      what the container wrote to its standard output
 * @param diagnostics what the container wrote to its standard error
 */
public record CapturedCall(int code, String output, String diagnostics) {
}
