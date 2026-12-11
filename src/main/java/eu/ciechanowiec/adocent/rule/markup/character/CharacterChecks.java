package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every markup rule about a banned character.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 *
 * @param vocabulary the exact names protected by character checks
 */
public record CharacterChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new NoDashes(this.vocabulary()),
            new NoCurlyQuotes(this.vocabulary()),
            new NoUnicodeEllipsis(this.vocabulary()),
            new NoBreakSpace(),
            new TrailingWhitespace()
        );
    }
}
