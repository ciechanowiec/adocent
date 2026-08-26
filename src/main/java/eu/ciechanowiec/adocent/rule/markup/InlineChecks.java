package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every markup rule about an inline mark.
 *
 * <p>The batch exists so that no one type has to name twenty-eight rules.
 */
record InlineChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new InlineFormatting(),
            new CodeInItalics(),
            new AsteriskInCode(),
            new PlusDelimiterInCode(),
            new ParagraphHeaderCase(),
            new SplitCodeDlist()
        );
    }
}
