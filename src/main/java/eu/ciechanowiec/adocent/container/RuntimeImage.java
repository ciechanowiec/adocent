package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.regex.Pattern;

/**
 * The container image that supplies the tools adocent calls.
 *
 * <p>The image is named by the digest of the image index published for one release and never by a
 * tag, so the reference a JAR carries resolves to the same bytes for as long as that JAR exists. The
 * form is fixed here rather than trusted, because a reference that lost its digest would silently
 * become a moving target.
 *
 * <p>A digest of nothing but zeros is well formed and still names nothing. It is what the build
 * writes until a release publishes the image, so a copy of adocent built from a source checkout
 * carries it, and a copy carrying it can start no container at all. Refusing it here is what turns
 * that into one sentence saying so, rather than into whatever the Docker daemon says about an image
 * index that was never pushed.
 *
 * @param reference the immutable image reference, in the form
 *                  {@code ghcr.io/ciechanowiec/adocent@sha256:<digest>}
 */
public record RuntimeImage(String reference) {

    private static final Pattern FORM = Pattern.compile("ghcr\\.io/ciechanowiec/adocent@sha256:[0-9a-f]{64}");

    private static final String UNPUBLISHED = "ghcr.io/ciechanowiec/adocent@sha256:" + "0".repeat(64);

    /**
     * Creates the reference to the runtime image.
     *
     * @throws FailedRunException when the reference names the image by anything but a digest, or
     *                            names the image no release has published
     */
    public RuntimeImage {
        if (!FORM.matcher(reference).matches()) {
            throw new FailedRunException(
                ("The runtime image reference %s is not of the form "
                    + "ghcr.io/ciechanowiec/adocent@sha256:<digest>").formatted(reference)
            );
        }
        if (UNPUBLISHED.equals(reference)) {
            throw new FailedRunException(
                ("The runtime image reference %s names no published image, so this copy of adocent "
                    + "was built outside a release and can run no container command").formatted(reference)
            );
        }
    }

    /**
     * Says whether a carried reference names an image a run could start.
     *
     * @param reference the reference a copy of the JAR carries
     * @return whether that reference names a published image
     */
    public static boolean published(String reference) {
        return FORM.matcher(reference).matches() && !UNPUBLISHED.equals(reference);
    }
}
