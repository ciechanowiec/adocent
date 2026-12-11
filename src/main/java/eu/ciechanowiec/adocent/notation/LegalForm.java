package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalValue;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * One legal form and its requirements in the bundled source catalog.
 */
public final class LegalForm {

    private final JsonNode definition;

    LegalForm(JsonNode definition) {
        this.definition = definition;
    }

    /**
     * Gives the form identity, scoped by source type.
     *
     * @return the stable identity
     */
    public String id() {
        return this.definition.get("id").asString();
    }

    /**
     * Gives the source type owning this meaning of the form.
     *
     * @return the source-type identity
     */
    public String type() {
        return this.definition.get("type").asString();
    }

    /**
     * Gives the localized value identity.
     *
     * @return the wording key
     */
    public LegalValue value() {
        return new LegalValue(this.definition.get("value").asString());
    }

    /**
     * Gives the Polish dictionary form used by prose rules.
     *
     * @return the uninflected form
     */
    public String lemma() {
        return this.definition.get("lemma").asString();
    }

    /**
     * Gives the capitalization policy for the form.
     *
     * @return common or proper
     */
    public String letterCase() {
        return this.definition.get("case").asString();
    }

    /**
     * Gives the place of this form in the legal hierarchy.
     *
     * @return the force, absent for decisions and positions
     */
    public Optional<String> force() {
        return Optional.ofNullable(this.definition.get("force")).map(JsonNode::asString);
    }

    /**
     * Gives identifying fields required by this form in addition to its type.
     *
     * @return stable field keys
     */
    public List<String> extraRequired() {
        return this.definition.get("extraRequired").valueStream().map(JsonNode::asString).toList();
    }

    /**
     * Gives legal characters admitted for this form when it states a character.
     *
     * @return the restricted values, or an empty list when the shape alone applies
     */
    public List<LegalValue> characters() {
        return Optional.ofNullable(this.definition.get("characters")).stream()
            .flatMap(JsonNode::valueStream).map(value -> new LegalValue(value.asString())).toList();
    }
}
