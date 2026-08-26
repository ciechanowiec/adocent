package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every markup rule about a whole block, a banned character, or what the renderer said.
 *
 * <p>The batch exists so that no one type has to name twenty-eight rules.
 */
record BlockChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new VerbatimFlushLeft(),
            new LanguageTaggedListing(),
            new OneSentencePerLine(),
            new NoDashes(),
            new NoCurlyQuotes(),
            new NoUnicodeEllipsis(),
            new RenderDiagnostics(),
            new UnrenderedFootnote()
        );
    }
}
