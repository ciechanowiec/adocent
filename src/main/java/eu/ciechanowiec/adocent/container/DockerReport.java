package eu.ciechanowiec.adocent.container;

import java.util.Locale;

/**
 * What a Docker call that adocent watched rather than passed through said and returned.
 *
 * <p>Only the preflight is watched this way. A watched call writes nothing to the streams of the
 * person who ran adocent, so its output stays available for adocent to read and never mixes into what
 * a command produces.
 *
 * @param code the exit code the Docker call returned
 * @param text the combined standard output and standard error of the Docker call
 */
public record DockerReport(int code, String text) {

    private static final int SUCCESS = 0;

    private static final String DENIAL = "permission denied";

    /**
     * Tells whether the Docker call did what it was asked.
     *
     * @return {@code true} when the call returned the success exit code
     */
    public boolean successful() {
        return this.code() == SUCCESS;
    }

    /**
     * Tells whether Docker refused the call because the account may not reach the Docker socket.
     *
     * @return {@code true} when the call reported a permission denial
     */
    public boolean denied() {
        return this.text().toLowerCase(Locale.ROOT).contains(DENIAL);
    }
}
