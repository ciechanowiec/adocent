package eu.ciechanowiec.adocent.lexicon;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * A schema-checked catalog whose lexical identities and Java expressions are also valid.
 *
 * @param name the bundled catalog basename
 */
record CorpusCatalog(String name) {

    private static final Map<String, List<String>> EXPRESSIONS = Map.of(
        "patterns", List.of(""), "replacements", List.of("pattern"), "transformations", List.of("pattern"),
        "variants", List.of("first", "second"), "contractions", List.of("expanded"), "verbForms", List.of("pattern")
    );

    Map<String, JsonNode> entries() {
        return entries(new CarriedJson(this.name()).parsed());
    }

    static Map<String, JsonNode> entries(JsonNode catalog) {
        JsonNode corpora = catalog.get("corpora");
        corpora.valueStream().forEach(CorpusCatalog::validate);
        return corpora.propertyNames().stream().collect(
            Collectors.toUnmodifiableMap(Function.identity(), corpora::get)
        );
    }

    private static void validate(JsonNode corpus) {
        String kind = corpus.get("kind").asString();
        JsonNode entries = corpus.get("entries");
        List<String> fields = EXPRESSIONS.getOrDefault(kind, List.of());
        entries.valueStream().forEach(
            entry -> fields.forEach(field -> expression(field.isEmpty() ? entry : entry.get(field)))
        );
        switch (kind) {
            case "counts", "identities" -> distinct(entries, "word");
            case "lightVerbs" -> distinct(entries, "id");
            case null, default -> {
            }
        }
    }

    private static void expression(JsonNode entry) {
        try {
            Pattern.compile(entry.asString());
        } catch (PatternSyntaxException exception) {
            throw new FailedRunException("Invalid expression in the lexical catalog: " + entry.asString(), exception);
        }
    }

    private static void distinct(JsonNode entries, String field) {
        List<String> written = entries.valueStream().map(entry -> entry.get(field).asString()).toList();
        Set<String> distinct = Set.copyOf(written);
        if (written.size() != distinct.size()) {
            throw new FailedRunException("Duplicate lexical identity in field " + field);
        }
    }
}
