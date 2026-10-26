package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * The signature vocabulary and grammar traced to one court-office instrument.
 */
public final class CourtRepertory {

    private final JsonNode definition;

    CourtRepertory(JsonNode definition) {
        this.definition = definition;
    }

    /**
     * Gives the family identity.
     *
     * @return the stable family identity
     */
    public String id() {
        return this.definition.get("id").asString();
    }

    /**
     * Gives the legal order to which the family belongs.
     *
     * @return polish or eu
     */
    public String legalOrder() {
        return this.definition.get("legalOrder").asString();
    }

    /**
     * Gives the symbols in their official capitalization.
     *
     * @return the closed symbol list
     */
    public List<String> symbols() {
        return this.words("symbols");
    }

    /**
     * Checks whether an issuing body belongs to this grammar.
     *
     * @param issuer the issuing body's name
     * @return whether this family describes it
     */
    public boolean covers(CharSequence issuer) {
        return Pattern.compile(this.definition.get("issuerPattern").asString()).matcher(issuer).matches();
    }

    /**
     * Builds the signature grammar from the catalog's closed vocabulary.
     *
     * @return the signature pattern, without case folding
     */
    public Pattern pattern() {
        String grammar = this.definition.get("grammar").asString();
        return Pattern.compile(
            grammar.replace("{symbol}", PolishLegalNotation.alternatives(this.symbols()))
                .replace("{seat}", PolishLegalNotation.alternatives(this.words("seats")))
                .replace("{suffix}", PolishLegalNotation.alternatives(this.words("suffixes")))
        );
    }

    private List<String> words(String key) {
        return this.definition.get(key).valueStream().map(JsonNode::asString).toList();
    }
}
