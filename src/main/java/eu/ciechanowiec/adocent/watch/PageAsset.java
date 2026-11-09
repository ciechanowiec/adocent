package eu.ciechanowiec.adocent.watch;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One file of the page that holds the preview, as the JAR carries it.
 *
 * <p>The modules and stylesheets of the page are compiled into the watch directory of the JAR, and each is
 * served at an address of its own name. A name is lowercase letters and hyphens, so no address reaches
 * outside that directory.
 *
 * @param resource the absolute path of the file inside the JAR
 * @param type     the media type the file is served as
 */
record PageAsset(String resource, String type) {

    private static final Pattern ADDRESS = Pattern.compile("/_adocent/([a-z][a-z-]*)\\.(js|css)");

    private static final Map<String, String> TYPES = Map.of(
        "js", "text/javascript; charset=utf-8",
        "css", "text/css; charset=utf-8"
    );

    /**
     * Finds the module or stylesheet an address names.
     *
     * @param path the path of the address
     * @return the file, or an empty result when the address names none the JAR carries
     */
    static Optional<PageAsset> at(String path) {
        Matcher matched = ADDRESS.matcher(path);
        if (!matched.matches()) {
            return Optional.empty();
        }
        String resource = "/watch/%s.%s".formatted(matched.group(1), matched.group(2));
        String type = Objects.requireNonNull(TYPES.get(matched.group(2)));
        return Optional.ofNullable(PageAsset.class.getResource(resource)).map(_ -> new PageAsset(resource, type));
    }
}
