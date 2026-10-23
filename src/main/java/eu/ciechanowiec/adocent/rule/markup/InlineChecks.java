package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every markup rule about an inline mark.
 *
 * @param vocabulary exact project names
 *
 *                   <p>The batch exists so that no one type has to name twenty-nine rules.
 */
record InlineChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new InlineFormatting(),
            new ItalicsInsideWord(),
            new ScriptBoundary(),
            new CodedComma(),
            new CodeInItalics(),
            new AsteriskInCode(),
            new HashInCode(),
            new PlusDelimiterInCode(),
            new ParagraphHeaderCase(this.vocabulary()),
            new SplitCodeDlist(),
            new LanguageSpanSpelling(this.vocabulary())
        );
    }
}
