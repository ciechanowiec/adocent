package eu.ciechanowiec.adocent.host;

import java.util.Locale;

/**
 * The operating system the run sits on.
 *
 * <p>Only one question is asked of it: whether it is macOS, which opens an address with a command of
 * its own.
 *
 * @param name the operating-system name, as the running process reports it
 */
public record HostSystem(String name) {

    private static final String MAC = "mac";

    /**
     * Reads the system the running process sits on.
     *
     * @return the host system of this run
     */
    public static HostSystem current() {
        return new HostSystem(System.getProperty("os.name", ""));
    }

    /**
     * Tells whether this system is macOS, which opens an address with a command of its own.
     *
     * @return {@code true} on macOS, {@code false} on every other host system
     */
    public boolean macOs() {
        return this.name().toLowerCase(Locale.ROOT).contains(MAC);
    }
}
