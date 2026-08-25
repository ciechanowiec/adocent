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
 * @param reference the immutable image reference, in the form
 *                  {@code ghcr.io/ciechanowiec/adocent@sha256:<digest>}
 */
public record RuntimeImage(String reference) {

    private static final Pattern FORM = Pattern.compile("ghcr\\.io/ciechanowiec/adocent@sha256:[0-9a-f]{64}");

    /**
     * Creates the reference to the runtime image.
     *
     * @throws FailedRunException when the reference names the image by anything but a digest
     */
    public RuntimeImage {
        if (!FORM.matcher(reference).matches()) {
            throw new FailedRunException(
                ("The runtime image reference %s is not of the form "
                    + "ghcr.io/ciechanowiec/adocent@sha256:<digest>").formatted(reference)
            );
        }
    }
}
