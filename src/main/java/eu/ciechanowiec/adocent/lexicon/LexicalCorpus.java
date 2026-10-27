package eu.ciechanowiec.adocent.lexicon;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * One named dataset from the bundled rule or citation catalogs.
 *
 * <p>The schema establishes the shape before any consumer reads it. The accessors preserve order
 * and return immutable typed values. No consumer can alter the privately held catalog nodes.
 *
 * @param name the stable corpus identifier
 */
public record LexicalCorpus(String name) {

    private static final Map<String, JsonNode> CORPORA = Stream.of("rule-wording", "citation-lexicons")
        .map(catalog -> new CorpusCatalog(catalog).entries())
        .flatMap(corpora -> corpora.entrySet().stream())
        .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    /**
     * Gives the carried corpus identifiers in a deterministic order.
     *
     * @return every declared corpus identifier
     */
    public static List<String> names() {
        return CORPORA.keySet().stream().sorted().toList();
    }

    /**
     * Gives the declared data shape.
     *
     * @return the corpus kind
     */
    public String kind() {
        return this.node().get("kind").asString();
    }

    /**
     * Gives the language whose wording this corpus contains.
     *
     * @return en, pl, or any for shared wording
     */
    public String language() {
        return this.node().get("language").asString();
    }

    /**
     * Reads a list of literal terms or expressions without changing their interpretation.
     *
     * @return the entries in their declared order
     */
    public List<String> strings() {
        return this.entries("terms", "patterns").map(JsonNode::asString).toList();
    }

    /**
     * Reads ordered replacement advice or spelling transformations.
     *
     * @return the expression and replacement pairs
     */
    public List<LexicalReplacement> replacements() {
        return this.entries("replacements", "transformations", "verbForms")
            .map(entry -> new LexicalReplacement(entry.get("pattern").asString(), entry.get("replacement").asString()))
            .toList();
    }

    /**
     * Reads the two sides of each contraction without delimiter parsing.
     *
     * @return expanded expressions and contracted wording
     */
    public List<LexicalReplacement> contractions() {
        return this.entries("contractions")
            .map(entry -> new LexicalReplacement(entry.get("expanded").asString(), entry.get("contracted").asString()))
            .toList();
    }

    /**
     * Reads spelling alternatives together with their dialect preference.
     *
     * @return the ordered spelling pairs
     */
    public List<SpellingVariants> variants() {
        return this.entries("variants").map(
            entry -> new SpellingVariants(
                entry.get("first").asString(), entry.get("second").asString(), entry.get("preferred").asBoolean()
            )
        ).toList();
    }

    /**
     * Reads exact cardinal values without a floating-point conversion.
     *
     * @return the cardinal entry for each written lexeme
     */
    public Map<String, CardinalValue> counts() {
        return this.entries("counts").collect(
            Collectors.toUnmodifiableMap(
                entry -> entry.get("word").asString(),
                CardinalValue::read
            )
        );
    }

    /**
     * Reads the semantic identity of each universal or superlative lexeme.
     *
     * @return the declared lexical identities
     */
    public Map<String, String> identities() {
        return this.entries("identities").collect(
            Collectors.toUnmodifiableMap(
                entry -> entry.get("word").asString(), entry -> entry.get("identity").asString()
            )
        );
    }

    /**
     * Reads the English lexical constructions used by the buried-verb check.
     *
     * @return the ordered action constructions
     */
    public List<ActionWording> actions() {
        return this.entries("actions").map(LexicalCorpus::action).toList();
    }

    /**
     * Reads Polish light verbs and their noun-to-verb mappings.
     *
     * @return the ordered groups of lemma pairs
     */
    public List<LightVerbWording> lightVerbs() {
        return this.entries("lightVerbs").map(
            entry -> new LightVerbWording(
                entry.get("id").asString(), entry.get("verbs").valueStream().map(JsonNode::asString).toList(),
                dictionary(entry.get("replacements"))
            )
        ).toList();
    }

    /**
     * Reads verb inflections by their declared roles rather than their array positions.
     *
     * @return the four required forms of the verb
     */
    public VerbForms verbForms() {
        JsonNode forms = this.data("verbForms");
        return new VerbForms(
            form(forms, "base"), form(forms, "present"), form(forms, "past"), form(forms, "progressive")
        );
    }

    private static String form(JsonNode forms, String name) {
        JsonNode entry = forms.get(name);
        return entry.get("pattern").asString();
    }

    private static ActionWording action(JsonNode entry) {
        JsonNode verb = entry.get("verb");
        JsonNode noun = entry.get("noun");
        return new ActionWording(
            new VerbForms(
                verb.get("base").asString(), verb.get("present").asString(),
                verb.get("past").asString(), verb.get("progressive").asString()
            ),
            new ActionNoun(
                noun.get("word").asString(), noun.get("article").asString(),
                noun.get("preposition").asString(), noun.get("replacement").asString()
            )
        );
    }

    private static Map<String, String> dictionary(JsonNode entries) {
        return entries.propertyNames().stream().collect(
            Collectors.toUnmodifiableMap(Function.identity(), name -> entries.get(name).asString())
        );
    }

    private JsonNode node() {
        return Optional.ofNullable(CORPORA.get(this.name()))
            .orElseThrow(() -> new FailedRunException("Unknown lexical corpus: " + this.name()));
    }

    private Stream<JsonNode> entries(String... kinds) {
        return this.data(kinds).valueStream();
    }

    private JsonNode data(String... kinds) {
        if (!List.of(kinds).contains(this.kind())) {
            throw new FailedRunException("Unexpected lexical corpus kind for " + this.name() + ": " + this.kind());
        }
        return this.node().get("entries");
    }
}
