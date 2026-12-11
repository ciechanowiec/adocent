package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.SettingDefinition;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * The export behavior and resources a {@code convert} entry selects.
 *
 * <p>Each of the three resource paths names a file the project supplies in place of one the adocent archive
 * carries. A configured path is a path adocent will read, so it meets project path safety here, while
 * whether the file it names exists and is usable is read at conversion time rather than while the
 * configuration file is checked.
 *
 * <p>Every resource path is optional, so a configuration file that omits one leaves the carried resource
 * standing in its place. The footnote placement and the section about the document are optional too, and
 * a configuration file that omits either leaves the default the configuration schema declares standing.
 *
 * @param configuration the parsed configuration file
 */
public record ConfiguredConversion(JsonNode configuration) {

    private static final String ENTRY = "convert";

    private static final List<String> THEME = List.of("pdf", "theme");

    private static final List<String> FONTS = List.of("pdf", "fontsDirectory");

    private static final List<String> REFERENCE = List.of("docx", "referenceDocument");

    /**
     * Gives the placement of PDF and Word notes after schema validation.
     *
     * @return the configured placement, or the placement the configuration schema declares when omitted
     */
    public FootnotePlacement footnotes() {
        return FootnotePlacement.valueOf(this.setting("footnotes").asString().toUpperCase(Locale.ROOT));
    }

    /**
     * Says whether exports retain the configured section about the document.
     *
     * @return whether the configuration includes the section, or the default the configuration schema declares
     *         when omitted
     */
    public boolean includeAbout() {
        return this.setting("includeAbout").asBoolean();
    }

    private JsonNode setting(String key) {
        return Optional.ofNullable(this.configuration().get(ENTRY))
            .map(entry -> entry.get(key))
            .orElseGet(() -> new SettingDefinition(ENTRY, key).defaultValue());
    }

    /**
     * Gives the conversion profiles after schema validation.
     *
     * @return every declared profile, in the order the configuration file declares them, or none
     *         when the configuration file declares no profile
     */
    public List<ConversionProfile> profiles() {
        return Optional.ofNullable(this.configuration().get(ENTRY))
            .map(entry -> entry.get("profiles"))
            .map(ConfiguredConversion::profiled)
            .orElse(List.of());
    }

    private static List<ConversionProfile> profiled(JsonNode profiles) {
        return profiles.properties().stream()
            .map(profile -> declared(profile.getKey(), profile.getValue().get("attributes")))
            .toList();
    }

    /**
     * Gives the PDF theme the project supplies.
     *
     * @return the configured theme path, relative to the project repository, or empty when the
     *         configuration file names none
     */
    public Optional<Path> theme() {
        return this.written(THEME);
    }

    /**
     * Gives the font directory the project supplies.
     *
     * <p>The directory is searched before the one the adocent archive carries rather than in place of
     * it, so a project naming one adds fonts rather than taking the carried fonts away.
     *
     * @return the configured font directory, relative to the project repository, or empty when the
     *         configuration file names none
     */
    public Optional<Path> fonts() {
        return this.written(FONTS);
    }

    /**
     * Gives the DOCX reference document the project supplies.
     *
     * @return the configured reference document, relative to the project repository, or empty when
     *         the configuration file names none
     */
    public Optional<Path> reference() {
        return this.written(REFERENCE);
    }

    /**
     * Applies project path safety to every configured path.
     *
     * @param repository the project repository a configured path has to stay inside
     * @throws FailedRunException when a configured path leaves the project repository
     */
    void validated(ProjectRepository repository) {
        Path root = repository.root();
        Stream.of(THEME, FONTS, REFERENCE).forEach(
            keys -> this.written(keys).ifPresent(written -> repository.required(root.resolve(written)))
        );
    }

    private static ConversionProfile declared(String name, JsonNode attributes) {
        return new ConversionProfile(
            name,
            attributes.properties().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, attribute -> attribute.getValue().asString()))
        );
    }

    private Optional<Path> written(Iterable<String> keys) {
        Optional<JsonNode> value = Optional.ofNullable(this.configuration().get(ENTRY));
        for (String key : keys) {
            value = value.map(node -> node.get(key));
        }
        return value.map(JsonNode::asString).filter(text -> !text.isEmpty()).map(Path::of);
    }
}
