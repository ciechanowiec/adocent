package eu.ciechanowiec.adocent.rule.prose.fluff;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every prose rule about wording that fills space without carrying content.
 *
 * <p>The batch keeps the related prose rules together.
 */
@UtilityClass
public final class AntiFluffChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(
            new Patronizing(),
            new EditingCommentary(),
            new TooWordy(),
            new Cliches(),
            new WeakeningWords(),
            new EmptyLeadIn()
        );
    }
}
