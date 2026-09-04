package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.RuntimeImage;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.host.JarVersion;
import java.util.stream.Stream;
import picocli.CommandLine.IVersionProvider;

/**
 * What the version option of the root writes.
 *
 * <p>The option and the version command answer the same question, so they answer it with the same
 * lines rather than each composing its own. What the two differ in is only where the answer is
 * asked for: the option is read by the parser before any command exists, and the command is one.
 *
 * @param image the runtime image reference this copy of the JAR carries
 */
record ReportedVersion(RuntimeImageReference image) implements IVersionProvider {

    /**
     * Reports on the reference the build compiled into this copy of the JAR.
     */
    ReportedVersion() {
        this(new RuntimeImageReference());
    }

    /*
     * The copy of adocent the runtime image carries has no image left to name, and so writes its
     * version alone. So does a copy carrying a placeholder rather than the digest of a released or a
     * locally built image, because reporting the placeholder would read as an image that exists.
     */
    @Override
    public String[] getVersion() {
        return Stream.concat(
            Stream.of(new JarVersion().reported()),
            this.image().startable().map(RuntimeImage::reference).stream()
        ).toArray(String[]::new);
    }
}
