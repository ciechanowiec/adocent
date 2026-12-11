package eu.ciechanowiec.adocent.host.resource;

import eu.ciechanowiec.adocent.host.FailedRunException;

/**
 * The adocent version this copy of the JAR was built as.
 *
 * <p>The version is read from a resource the build writes rather than from the archive manifest,
 * because the shaded archive is assembled with a manifest naming only its entry point, its class path
 * and its runtime settings, and a copy of adocent unpacked out of its archive would answer nothing at
 * all. Every copy of the JAR carries this resource, so its absence is a broken build rather than a
 * question a run answers.
 *
 * @param resource the absolute path of the version inside the JAR
 */
public record JarVersion(String resource) {

    private static final String COMPILED = "/host/jar-version.txt";

    /**
     * Reads the version from the path the build writes it to.
     */
    public JarVersion() {
        this(COMPILED);
    }

    /**
     * Gives the version this copy of the JAR was built as.
     *
     * @return the adocent version
     * @throws FailedRunException when the JAR carries no version at this path
     */
    public String reported() {
        return new CarriedResource(this.resource()).text().strip();
    }
}
