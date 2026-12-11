package eu.ciechanowiec.adocent.rule.prose.grammar;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * The batch of prose rules that read a sentence through a model rather than through a pattern.
 *
 * <p>The rules read the parts of speech the grammar engine gives the words of a sentence.
 * They retain their separate grammatical predicates and source scopes.
 */
@UtilityClass
public final class AnalyzedChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(
            new BuriedVerb()
        );
    }
}
