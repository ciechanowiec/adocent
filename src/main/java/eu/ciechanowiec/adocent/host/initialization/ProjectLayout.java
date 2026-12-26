package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The fixed layout of the files adocent puts in a project repository.
 *
 * <p>The layout is part of the specification rather than a discovery, so it is written out here and
 * the initialization resources of the JAR mirror it exactly. Every path is relative to the project
 * repository root and is written with forward slashes, which is how the specification writes it and
 * how a rule reports it.
 *
 * @param guidelines the selection governing which controlled guidelines are required
 */
record ProjectLayout(WritingGuidelines guidelines) {

    private static final String ADOCENT = ".adocent";

    private static final String PATH = "path";

    private static final JsonNode CATALOG = new CarriedJson("project-files").parsed();

    private static final List<String> DIRECTORIES = CATALOG.get("directories").valueStream()
        .map(entry -> entry.get(PATH).asString()).toList();

    private static final List<String> CONTROLLED = paths("controlled");

    private static final List<String> INITIALIZED = paths("initialized");

    private static final List<String> TEMPLATES = paths("template");

    private static final List<String> GUARDED = paths("guarded");

    ProjectLayout() {
        this(WritingGuidelines.defaults());
    }

    private static List<String> paths(String policy) {
        return CATALOG.get("files").valueStream()
            .filter(entry -> policy.equals(entry.get("policy").asString()))
            .map(entry -> entry.get(PATH).asString()).toList();
    }

    List<String> directories() {
        return DIRECTORIES;
    }

    List<String> closedDirectories() {
        return CATALOG.get("directories").valueStream()
            .filter(entry -> !entry.get("allowAdditionalEntries").asBoolean())
            .map(entry -> entry.get(PATH).asString()).toList();
    }

    List<String> distinctDirectories() {
        return CATALOG.get("directories").valueStream()
            .filter(ProjectLayout::distinct)
            .map(entry -> entry.get(PATH).asString()).toList();
    }

    private static boolean distinct(JsonNode entry) {
        return Optional.ofNullable(entry.get("distinctSiblingContents")).map(JsonNode::asBoolean).orElse(false);
    }

    List<String> optionalDirectories() {
        return CATALOG.get("optionalDirectories").valueStream().map(JsonNode::asString).toList();
    }

    List<String> requiredFiles() {
        return CATALOG.get("files").valueStream()
            .map(entry -> entry.get(PATH).asString())
            .filter(path -> path.startsWith(ADOCENT + '/')).toList();
    }

    List<String> controlledFiles() {
        return CATALOG.get("files").valueStream()
            .filter(entry -> "controlled".equals(entry.get("policy").asString()))
            .filter(this::selected)
            .map(entry -> entry.get(PATH).asString()).toList();
    }

    List<String> forbiddenGuidelines() {
        return CATALOG.get("files").valueStream()
            .filter(entry -> !this.selected(entry))
            .map(entry -> entry.get(PATH).asString()).toList();
    }

    private boolean selected(JsonNode entry) {
        return Optional.ofNullable(entry.get("guidelineLanguage"))
            .map(JsonNode::asString).map(this.guidelines()::includes).orElse(true);
    }

    /**
     * Gives the symbolic links the project holds, each a second way to a directory the layout names.
     *
     * @param repository the repository the links belong to
     * @return the links of the catalog, in its order
     */
    static List<ControlledLink> links(ProjectRepository repository) {
        return CATALOG.get("links").valueStream()
            .map(entry -> new ControlledLink(repository, entry.get(PATH).asString(), entry.get("target").asString()))
            .toList();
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
