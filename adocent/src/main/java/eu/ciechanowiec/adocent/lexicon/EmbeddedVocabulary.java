package eu.ciechanowiec.adocent.lexicon;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * The language-neutral and language-specific terms supplied by the application.
 *
 * @param language the document language
 */
public record EmbeddedVocabulary(Language language) {

    private static final JsonNode GROUPS = new CarriedJson("embedded-vocabulary").parsed().get("groups");

    /**
     * Reads the applicable groups without interpreting the vocabulary's case syntax.
     *
     * @return the declared entries, including the exact-name and first-letter notation
     */
    public List<String> entries() {
        return GROUPS.valueStream().filter(this::applies)
            .flatMap(group -> group.get("entries").valueStream()).map(JsonNode::asString).toList();
    }

    private boolean applies(JsonNode group) {
        JsonNode declared = group.get("language");
        String declaredLanguage = declared.asString();
        return "any".equals(declaredLanguage) || this.language().label().equals(declaredLanguage);
    }
}
