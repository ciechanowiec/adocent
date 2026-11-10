package eu.ciechanowiec.adocent.container;

import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One host directory a container sees, and the place it sees it at.
 *
 * <p>Docker reads the value of its mount option as one line of comma-separated fields, each a key and
 * a value. A host path may hold a comma, a colon, a space or a quotation mark, as a folder named
 * {@code Raport 2024:25} or {@code Notes, drafts} does, and the shorter volume option splits its value
 * at every colon. The source field is therefore always written quoted, with each quotation mark inside
 * it doubled, so the path reaches Docker as the one field it is whatever it holds.
 *
 * @param source   the host directory, absolute and already past the checks its kind of mount needs
 * @param target   the absolute place inside the container where the directory is seen
 * @param readOnly whether the container may only read the directory
 */
public record BindMount(Path source, String target, boolean readOnly) {

    private static final String QUOTE = "\"";

    private static final String FIELDS = ",";

    private static final String READ_ONLY = "readonly";

    /**
     * Writes the mount the way the value of the container run mount option spells it.
     *
     * @return the type, the quoted source, the target, and the read-only mark where it applies
     */
    public String option() {
        Stream<String> fields = Stream.of("type=bind", quoted("source=" + this.source()), "target=" + this.target());
        return Stream.concat(fields, this.readOnly() ? Stream.of(READ_ONLY) : Stream.empty())
            .collect(Collectors.joining(FIELDS));
    }

    private static String quoted(String field) {
        return QUOTE + field.replace(QUOTE, QUOTE + QUOTE) + QUOTE;
    }
}
