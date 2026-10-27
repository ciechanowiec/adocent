package eu.ciechanowiec.adocent.lexicon;

import java.util.List;
import java.util.Map;

/**
 * Polish verb lemmas and their supported noun replacements.
 *
 * @param id           the stable construction identifier
 * @param verbs        the verb lemmas
 * @param replacements the direct verb for each noun lemma
 */
public record LightVerbWording(String id, List<String> verbs, Map<String, String> replacements) {

    /**
     * Retains immutable copies of the declared lemmas and replacements.
     */
    public LightVerbWording {
        verbs = List.copyOf(verbs);
        replacements = Map.copyOf(replacements);
    }
}
