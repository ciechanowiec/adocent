package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every markup rule about a whole block, a banned character, or what the renderer said.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 *
 * @param vocabulary the exact names protected by character checks
 */
record BlockChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new VerbatimFlushLeft(),
            new LanguageTaggedListing(),
            new SourceSyntax(),
            new SourceHighlighting(),
            new ParagraphLineBreak(),
            new NoDashes(this.vocabulary()),
            new NoCurlyQuotes(this.vocabulary()),
            new NoUnicodeEllipsis(this.vocabulary()),
            new NoBreakSpace(),
            new TrailingWhitespace(),
            new RenderDiagnostics()
        );
    }
}
