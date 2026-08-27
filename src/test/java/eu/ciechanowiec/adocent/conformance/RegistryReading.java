package eu.ciechanowiec.adocent.conformance;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The effective registry one run wrote, read back one language at a time.
 *
 * <p>The command answers both languages in one document, so which rules a language actually runs is
 * a question about the entries rather than about the run, and is asked here.
 *
 * @param written the standard output of the registry run
 */
record RegistryReading(String written) {

    private static final String IDENTIFIER = "id";

    private static final String APPLICABLE = "applicable";

    private static final String ENABLED = "enabled";

    /**
     * Names every rule the registry holds.
     *
     * @return every rule ID of the effective registry
     */
    Set<String> identifiers() {
        return this.entries()
            .map(rule -> rule.get(IDENTIFIER).asString())
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Names the rules that apply to one language and are switched on for it.
     *
     * @param language the label of the language to read the registry for
     * @return every rule ID that would run over a document in that language
     */
    Set<String> running(String language) {
        return this.entries()
            .filter(rule -> rule.get(APPLICABLE).get(language).asBoolean())
            .filter(rule -> rule.get(ENABLED).get(language).asBoolean())
            .map(rule -> rule.get(IDENTIFIER).asString())
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Says whether every entry answers both languages, for applicability and for being switched on.
     *
     * @param languages the labels of the languages every entry has to answer
     * @return whether no entry leaves a language unanswered
     */
    boolean answers(Set<String> languages) {
        return this.entries().allMatch(
            rule -> languages.stream().allMatch(
                language -> rule.get(APPLICABLE).has(language) && rule.get(ENABLED).has(language)
            )
        );
    }

    private Stream<JsonNode> entries() {
        return StreamSupport.stream(new ObjectMapper().readTree(this.written()).spliterator(), false);
    }
}
