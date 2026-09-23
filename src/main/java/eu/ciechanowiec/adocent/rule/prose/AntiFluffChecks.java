package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every prose rule about wording that fills space without carrying content.
 *
 * <p>The batch keeps the related prose rules together.
 */
record AntiFluffChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new Patronizing(),
            new EditingCommentary(),
            new TooWordy(),
            new Cliches()
        );
    }
}
