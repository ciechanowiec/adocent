package eu.ciechanowiec.adocent.container;

import java.util.Locale;

/**
 * The operating system the host run sits on.
 *
 * <p>Only one question is asked of it. On Linux the container shares the host kernel and writes
 * files as whatever numeric identity it runs under, so the identity has to be mapped or the container
 * leaves files the author cannot edit. On macOS and on Windows Subsystem for Linux the Docker virtual
 * machine already translates ownership, so mapping there would name identities that mean nothing.
 *
 * @param name the operating-system name, as the running process reports it
 */
public record HostSystem(String name) {

    private static final String LINUX = "linux";

    /**
     * Reads the system the running process sits on.
     *
     * @return the host system of this run
     */
    public static HostSystem current() {
        return new HostSystem(System.getProperty("os.name", ""));
    }

    /**
     * Tells whether a container on this system runs under the identity owning the repository root.
     *
     * @return {@code true} on Linux, {@code false} on every other host system
     */
    public boolean mapsRepositoryOwnership() {
        return this.name().toLowerCase(Locale.ROOT).contains(LINUX);
    }
}
