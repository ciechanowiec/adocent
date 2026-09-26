package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Arrays;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The language a document is read as when its filename does not choose one.
 *
 * <p>A filename ending in {@code .pl.adoc} always selects Polish, and every other document is read
 * in the language the configuration file names. The key is optional, so a configuration file that
 * omits it leaves the built-in value standing.
 *
 * @param configuration the parsed configuration file
 */
public record ConfiguredLanguage(JsonNode configuration) {

    private static final String KEY = "defaultLanguage";

    private static final Language BUILT_IN = Language.ENGLISH;

    /**
     * Gives the language a filename that chooses none is read in.
     *
     * @return the configured default language, or English when the file names none
     */
    public Language fallback() {
        return Optional.ofNullable(this.configuration().get(KEY))
            .map(JsonNode::asString)
            .flatMap(ConfiguredLanguage::named)
            .orElse(BUILT_IN);
    }

    private static Optional<Language> named(String label) {
        return Arrays.stream(Language.values())
            .filter(language -> language.label().equals(label))
            .findFirst();
    }
}
