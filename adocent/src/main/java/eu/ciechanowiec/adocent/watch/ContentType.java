package eu.ciechanowiec.adocent.watch;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The content type a local file is served as, read from the suffix of its name.
 *
 * <p>The files a rendering refers to are its images, stylesheets and scripts, and a browser refuses a
 * stylesheet or a script sent as anything but what it is. A suffix not listed is sent as plain bytes,
 * which a browser downloads rather than runs.
 *
 * @param file the file to serve
 */
record ContentType(Path file) {

    private static final String BYTES = "application/octet-stream";

    private static final Map<String, String> TYPES = Map.ofEntries(
        Map.entry("png", "image/png"),
        Map.entry("jpg", "image/jpeg"),
        Map.entry("jpeg", "image/jpeg"),
        Map.entry("gif", "image/gif"),
        Map.entry("svg", "image/svg+xml"),
        Map.entry("webp", "image/webp"),
        Map.entry("avif", "image/avif"),
        Map.entry("ico", "image/x-icon"),
        Map.entry("css", "text/css; charset=utf-8"),
        Map.entry("js", "text/javascript; charset=utf-8"),
        Map.entry("html", "text/html; charset=utf-8"),
        Map.entry("txt", "text/plain; charset=utf-8"),
        Map.entry("pdf", "application/pdf"),
        Map.entry("woff", "font/woff"),
        Map.entry("woff2", "font/woff2"),
        Map.entry("ttf", "font/ttf")
    );

    /**
     * Gives the content type.
     *
     * @return the content type the suffix names, or the type of plain bytes for a suffix not listed
     */
    String value() {
        String name = Optional.ofNullable(this.file().getFileName()).map(Path::toString).orElse("");
        int dot = name.lastIndexOf('.');
        return Optional.of(name.substring(dot + 1).toLowerCase(Locale.ROOT))
            .filter(_ -> dot >= 0)
            .flatMap(suffix -> Optional.ofNullable(TYPES.get(suffix)))
            .orElse(BYTES);
    }
}
