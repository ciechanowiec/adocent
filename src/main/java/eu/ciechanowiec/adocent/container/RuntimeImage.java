package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.regex.Pattern;

/**
 * The container image that supplies the tools adocent calls.
 *
 * <p>The image is named by a digest and never by a tag, so the reference a JAR carries resolves to
 * the same bytes for as long as that JAR exists. The form is fixed here rather than trusted, because
 * a reference that lost its digest would silently become a moving target.
 *
 * <p>A digest names the image in one of two ways, and which one a copy of adocent carries says where
 * that copy came from. A release names the image index it pushed, which a registry resolves. An
 * installer run from a source repository names the image it built on that host, which the local
 * image store resolves and no registry is asked about. Both are content addresses, so neither can
 * come to mean other bytes than the ones the copy carrying it was verified against.
 *
 * <p>A published digest of nothing but zeros is well formed and still names nothing. It is what the
 * build writes when no release and no installer has supplied a digest, so a copy left with it can
 * start no container at all. Refusing it here is what turns that into one sentence saying so, rather
 * than into whatever the Docker daemon says about an image index that was never pushed.
 *
 * @param reference the immutable image reference, in the form
 *                  {@code ghcr.io/ciechanowiec/adocent@sha256:<digest>} or {@code sha256:<image ID>}
 */
public record RuntimeImage(String reference) {

    private static final String DIGEST = "sha256:[0-9a-f]{64}";

    private static final Pattern RELEASED = Pattern.compile("ghcr\\.io/ciechanowiec/adocent@" + DIGEST);

    private static final Pattern LOCAL = Pattern.compile(DIGEST);

    private static final String UNPUBLISHED = "ghcr.io/ciechanowiec/adocent@sha256:" + "0".repeat(64);

    /**
     * Creates the reference to the runtime image.
     *
     * @throws FailedRunException when the reference names the image by anything but a digest, or
     *                            names the image no release and no installer has built
     */
    public RuntimeImage {
        if (!wellFormed(reference)) {
            throw new FailedRunException(
                ("The runtime image reference %s is not of the form "
                    + "ghcr.io/ciechanowiec/adocent@sha256:<digest> or sha256:<image ID>")
                    .formatted(reference)
            );
        }
        if (UNPUBLISHED.equals(reference)) {
            throw new FailedRunException(
                ("The runtime image reference %s names no image, so this copy of adocent was built "
                    + "outside a release and can run no container command. Installing from the "
                    + "adocent source repository with './install.sh' builds the runtime image and "
                    + "pins the installed copy to it").formatted(reference)
            );
        }
    }

    /**
     * Says whether a carried reference names an image a run could start.
     *
     * @param reference the reference a copy of the JAR carries
     * @return whether that reference names an image
     */
    public static boolean startable(String reference) {
        return wellFormed(reference) && !UNPUBLISHED.equals(reference);
    }

    private static boolean wellFormed(String reference) {
        return RELEASED.matcher(reference).matches() || LOCAL.matcher(reference).matches();
    }
}
