package eu.ciechanowiec.adocent.host.resource;

import lombok.experimental.UtilityClass;

/**
 * Where the Ruby runtime looks for the Java libraries a Ruby library asks for, which is the archive.
 *
 * <p>A Ruby library that wraps a Java library asks for it by its Maven coordinates, as the YAML reader a
 * PDF theme is read with asks for SnakeYAML and the cryptography a PDF conversion loads asks for Bouncy
 * Castle. Unless told otherwise, the runtime looks for such a library in the local Maven repository of
 * the account, reading the Maven settings of the account and of the Maven installation to find out
 * where that repository is, and runs the copy it finds there. A conversion would then read files
 * outside the repository and run code the archive does not carry, and a broken copy in that repository
 * would stop it.
 *
 * <p>The runtime looks first in the directory a property names, so the property names the library
 * directory of the Ruby runtime inside the archive, which holds every library the carried Ruby libraries
 * ask for. A lock file of Java libraries in the working directory, which a project could hold, is not
 * read at all.
 */
@UtilityClass
public final class CarriedRubyJars {

    /**
     * The system property that names the directory the runtime looks for Java libraries in.
     */
    public static final String HOME = "jars.home";

    /**
     * The system property that turns off reading a lock file of Java libraries.
     */
    public static final String SKIP_LOCK = "jars.skip.lock";

    /**
     * The library directory of the Ruby runtime, inside the archive.
     */
    public static final String CARRIED = "uri:classloader:/META-INF/jruby.home/lib/ruby/stdlib";

    /**
     * Points the Ruby runtime at the Java libraries the archive carries.
     *
     * <p>The runtime reads the properties when a Ruby library first asks for a Java library, so they are
     * set each time a Ruby runtime is started, before it loads any Ruby library.
     */
    public static void confined() {
        System.setProperty(HOME, CARRIED);
        System.setProperty(SKIP_LOCK, "true");
    }
}
