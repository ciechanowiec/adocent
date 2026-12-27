package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every markup rule about an inline mark.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 *
 * @param vocabulary exact project names
 */
public record InlineChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new InlineFormatting(),
            new ItalicsInsideWord(),
            new MarkBoundary(),
            new ScriptBoundary(),
            new ParagraphHeaderCase(this.vocabulary()),
            new SplitCodeDlist(),
            new LanguageSpanSpelling(this.vocabulary())
        );
    }
}
