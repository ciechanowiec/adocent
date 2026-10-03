package eu.ciechanowiec.adocent.host;

import java.util.List;
import java.util.Optional;

/**
 * The fixed layout of the files adocent puts in a project repository.
 *
 * <p>The layout is part of the specification rather than a discovery, so it is written out here and
 * the initialization resources of the JAR mirror it exactly. Every path is relative to the project
 * repository root and is written with forward slashes, which is how the specification writes it and
 * how a rule reports it.
 */
final class ProjectLayout {

    private static final String ADOCENT = ".adocent";

    private static final String RESOURCES = ".adocent/resources";

    private static final List<String> DIRECTORIES = List.of(
        ADOCENT,
        RESOURCES,
        ".adocent/resources/visuals",
        ".adocent/resources/sources",
        ".adocent/resources/conversion"
    );

    private static final List<String> CONTROLLED = List.of(
        ".editorconfig",
        ".gitattributes",
        "README-guideline-writing.adoc",
        ".adocent/adocent.schema.json",
        ".adocent/resources/visuals/.gitkeep",
        ".adocent/resources/sources/.gitkeep",
        ".adocent/resources/conversion/.gitkeep"
    );

    private static final List<String> INITIALIZED = List.of(
        ".adocent/adocent.yaml",
        ".adocent/vocabulary.txt"
    );

    private static final List<String> TEMPLATES = List.of("README.adoc");

    private static final List<String> GUARDED = List.of(IgnoredPaths.FILE);

    List<String> directories() {
        return DIRECTORIES;
    }

    List<String> controlledFiles() {
        return CONTROLLED;
    }

    List<String> initializedFiles() {
        return INITIALIZED;
    }

    List<String> templateFiles() {
        return TEMPLATES;
    }

    List<String> guardedFiles() {
        return GUARDED;
    }

    /**
     * Classifies a path of the project repository.
     *
     * @param relativePath the path relative to the project repository root, written with forward
     *                     slashes
     * @return the state the path carries, or an empty result for a path the layout does not reach
     */
    Optional<FileState> stateOf(String relativePath) {
        return state(relativePath)
            .or(
                () -> relativePath.startsWith(ADOCENT + '/')
                    ? Optional.of(FileState.FOREIGN)
                    : Optional.empty()
            );
    }

    private static Optional<FileState> state(String relativePath) {
        return CONTROLLED.contains(relativePath)
            ? Optional.of(FileState.CONTROLLED)
            : initialized(relativePath);
    }

    private static Optional<FileState> initialized(String relativePath) {
        return INITIALIZED.contains(relativePath)
            ? Optional.of(FileState.INITIALIZED)
            : rooted(relativePath);
    }

    private static Optional<FileState> rooted(String relativePath) {
        if (TEMPLATES.contains(relativePath)) {
            return Optional.of(FileState.TEMPLATE);
        }
        return GUARDED.contains(relativePath) ? Optional.of(FileState.GUARDED) : Optional.empty();
    }
}
