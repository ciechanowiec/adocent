package eu.ciechanowiec.adocent.watch;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * The address a file of the project repository is served at, relative to the preview address.
 *
 * <p>Each segment of the path is encoded on its own, so a name holding a space, a bracket or any other
 * character an address can't hold as it stands still names its file, while the slashes between the
 * segments stay slashes.
 *
 * @param path the file, relative to the project repository root, written with forward slashes
 */
record ServedAddress(String path) {

    /**
     * Gives the address a file is served at.
     *
     * @param path the file, relative to the project repository root, written with forward slashes
     * @return the address, which starts with a slash
     */
    static String of(String path) {
        return new ServedAddress(path).value();
    }

    /**
     * Gives the address.
     *
     * @return the address, which starts with a slash
     */
    String value() {
        return Arrays.stream(("/" + this.path()).split("/", -1))
            .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
            .collect(Collectors.joining("/"));
    }
}
