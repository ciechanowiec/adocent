package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every markup rule about a whole block or what the renderer said.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 */
@UtilityClass
final class BlockChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    static List<BuiltInCheck> all() {
        return List.of(
            new VerbatimFlushLeft(),
            new LanguageTaggedListing(),
            new SourceSyntax(),
            new SourceHighlighting(),
            new ParagraphLineBreak(),
            new RenderDiagnostics()
        );
    }
}
