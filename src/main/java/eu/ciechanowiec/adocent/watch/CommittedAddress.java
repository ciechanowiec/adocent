package eu.ciechanowiec.adocent.watch;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The address an image is served at as the last commit holds it, named by its Git object.
 *
 * <p>An address holding anything but a well-formed object name after the prefix is no committed
 * address, so a request naming a path through it reaches no file.
 *
 * @param object the name of the Git object holding the image
 */
record CommittedAddress(String object) {

    private static final String PREFIX = "/_adocent/committed/";

    private static final Pattern ADDRESS = Pattern.compile(
        Pattern.quote(PREFIX) + "(" + CommittedImages.OBJECT.pattern() + ")"
    );

    /**
     * Reads the committed address a request path names.
     *
     * @param path the path of the request
     * @return the address, or nothing when the path names no committed image
     */
    static Optional<CommittedAddress> at(String path) {
        Matcher matched = ADDRESS.matcher(path);
        return matched.matches() ? Optional.of(new CommittedAddress(matched.group(1))) : Optional.empty();
    }

    /**
     * Gives the address relative to the preview address.
     *
     * @return the address
     */
    String path() {
        return PREFIX + this.object();
    }
}
