package eu.ciechanowiec.adocent.document.engine;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * The styles one theme of {@link Rouge} gives tokens of code, read the way a rendered page reads
 * them.
 *
 * <p>The Ruby side finds the theme by its name, taking the theme a page falls back to for a name it
 * does not know, and tells the rules the qualified name of each token type and the declarations the
 * theme renders for it, such as {@code color: #dd1144;font-weight: bold}, joined by semicolons.
 *
 * @param theme  the name of the theme, such as github
 * @param tokens the qualified names of the token types to read, such as Keyword.Type
 * @param rules  what is told the name of each token type and the declarations of its style
 */
public record ThemeReading(String theme, List<String> tokens, BiConsumer<String, String> rules) {

    /**
     * Copies the token types so that the reading holds what it was given and nothing reaches them after.
     */
    public ThemeReading {
        tokens = List.copyOf(tokens);
    }
}
