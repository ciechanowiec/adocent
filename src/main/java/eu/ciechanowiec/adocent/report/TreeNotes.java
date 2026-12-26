package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.host.synchronization.TreeEntry;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * What the report of a new project notes beside each file and directory adocent wrote.
 *
 * <p>A note says what the entry is for in a few words, so a person meeting the layout for the first
 * time reads it once and knows where things go. Only the entries adocent wrote at the project root and
 * under {@code .adocent/} are noted, and a file the project brought along carries no note.
 *
 * @param commit        the abbreviated name of the initial commit, noted beside the Git directory
 * @param readmeCreated whether the run wrote {@code README.adoc} from the template
 */
record TreeNotes(String commit, boolean readmeCreated) {

    private static final String GIT_DIRECTORY = ".git";

    private static final String README = "README.adoc";

    private static final JsonNode CATALOG = new CarriedJson("project-files").parsed();

    private static final Map<String, String> FIXED = Stream.of("directories", "files", "links")
        .flatMap(kind -> CATALOG.get(kind).valueStream())
        .filter(entry -> !README.equals(entry.get("path").asString()))
        .collect(
            Collectors.toUnmodifiableMap(
                entry -> entry.get("path").asString(), entry -> entry.get("purpose").asString()
            )
        );

    Optional<String> of(TreeEntry entry) {
        return Optional.ofNullable(FIXED.get(entry.path())).or(() -> this.varying(entry.path()));
    }

    private Optional<String> varying(String path) {
        if (GIT_DIRECTORY.equals(path)) {
            return Optional.of("Git repository, initial commit %s".formatted(this.commit()));
        }
        return Optional.of(path)
            .filter(README::equals)
            .map(_ -> this.readmeCreated() ? "your document: start writing here" : "your document");
    }
}
