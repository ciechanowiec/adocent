package eu.ciechanowiec.adocent.facts;

import java.util.List;

/**
 * The content of one native verbatim block as the parser holds it, with its effective substitutions.
 *
 * <p>The text is what the parser read after preprocessing and block options such as a removed
 * indentation, so it can differ from the lines written in the source. The substitutions say whether
 * the displayed content still equals that text: a block substituting attributes, quotes or callouts
 * shows something else. The application attaches this fact from the native node itself.
 *
 * @param text          the native block content, lines joined by line feeds
 * @param substitutions the names of the substitutions the parser applies to the block, in order
 */
public record NativeContent(String text, List<String> substitutions) {

    /**
     * Copies the substitutions so that the fact stays the one the parser reported.
     */
    public NativeContent {
        substitutions = List.copyOf(substitutions);
    }

    @Override
    public List<String> substitutions() {
        return List.copyOf(this.substitutions);
    }
}
