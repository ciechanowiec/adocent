package eu.ciechanowiec.adocent.maven;

import java.util.Locale;
import java.util.Set;

/**
 * The operating system and the processor a build runs on, as Java names them.
 *
 * @param system    the name of the operating system
 * @param processor the name of the processor architecture
 */
record HostPlatform(String system, String processor) {

    private static final String ARM = "aarch64";

    private static final Set<String> LINUX = Set.of(ARM, "amd64");

    static HostPlatform current() {
        return new HostPlatform(System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    /**
     * Refuses a platform the text recognition of adocent does not run on.
     */
    void verified() {
        String name = this.system().toLowerCase(Locale.ROOT);
        boolean mac = name.startsWith("mac") && ARM.equals(this.processor());
        boolean linux = name.startsWith("linux") && LINUX.contains(this.processor());
        if (!mac && !linux) {
            throw new IllegalStateException(
                "adocent runs on macOS on Apple Silicon and on Linux on x64 or arm64, and this build runs on %s on %s"
                    .formatted(this.system(), this.processor())
            );
        }
    }
}
