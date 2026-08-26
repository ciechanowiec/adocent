package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every markup rule about a footnote and where it attaches.
 *
 * <p>The batch exists so that no one type has to name twenty-eight rules.
 */
record FootnoteChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new FootnotePunctuation(),
            new FootnoteBoundary(),
            new FootnoteBareBracket(),
            new AutolinkBoundary()
        );
    }
}
