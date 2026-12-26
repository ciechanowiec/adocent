package eu.ciechanowiec.adocent.watch;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * The local files one rendering refers to, which are the only files the preview server hands out.
 *
 * <p>The references are read from the attributes a browser loads or follows, and each is resolved the
 * way a browser resolves it from the address the rendering is served at, which is the directory of
 * the document. A reference naming a host, another scheme, or a place in the page itself names no
 * local file and is left out, and so is one that resolves outside the project repository.
 *
 * @param root      the project repository root
 * @param directory the directory of the document, which relative references are resolved against
 */
record ServedReferences(Path root, Path directory) {

    private static final Pattern REFERENCE = Pattern.compile(
        "(?U)\\b(?:src|href)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ELSEWHERE = Pattern.compile("^(?:[a-zA-Z][a-zA-Z0-9+.-]*:|//|#)");

    private static final Pattern TRAILER = Pattern.compile("[?#].*$");

    /**
     * Reads the local files a rendering refers to.
     *
     * @param html the rendering
     * @return every local file of the project repository the rendering refers to, absolute and normalized
     */
    Set<Path> of(String html) {
        return REFERENCE.matcher(html).results()
            .map(ServedReferences::target)
            .filter(target -> !target.isBlank() && !ELSEWHERE.matcher(target).find())
            .map(
                target -> URLDecoder.decode(
                    TRAILER.matcher(target).replaceFirst("").replace("+", "%2B"),
                    StandardCharsets.UTF_8
                )
            ).filter(target -> !target.isEmpty())
            .map(this::resolved)
            .filter(path -> path.startsWith(this.root()))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Reads the local files a rendering refers to, together with every changed image it shows, which a
     * drawing written into the page shows through no address of its own.
     *
     * @param html     the rendering
     * @param pictures every image of the rendering that differs from the last commit
     * @return every local file of the project repository the rendering refers to or shows, absolute and
     *         normalized
     */
    Set<Path> of(String html, JsonNode pictures) {
        return Stream.concat(
            this.of(html).stream(),
            pictures.valueStream().map(picture -> picture.path("path"))
                .filter(JsonNode::isString)
                .map(path -> this.root().resolve(path.asString()).toAbsolutePath().normalize())
                .filter(path -> path.startsWith(this.root()))
        ).collect(Collectors.toUnmodifiableSet());
    }

    private Path resolved(String target) {
        Path base = target.startsWith("/") ? this.root() : this.directory();
        String relative = target.startsWith("/") ? target.substring(1) : target;
        return base.resolve(relative).toAbsolutePath().normalize();
    }

    private static String target(MatchResult found) {
        return Optional.ofNullable(found.group(1)).orElseGet(() -> found.group(2));
    }
}
