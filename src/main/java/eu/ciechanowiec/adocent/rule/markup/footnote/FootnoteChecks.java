package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every markup rule about a footnote, where it attaches, and whether the renderer expanded it.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 */
@UtilityClass
public final class FootnoteChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(
            new FootnotePunctuation(),
            new FootnoteBoundary(),
            new FootnoteBareBracket(),
            new AutolinkBoundary(),
            new UnrenderedFootnote()
        );
    }
}
