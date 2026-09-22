package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.CharacterReferences;
import java.util.regex.Pattern;

/**
 * One page of markup, read for the text the page shows.
 *
 * <p>An archived web source is the page as it stood, scripts and styling included, and neither of
 * those is anything a reader saw, so both are dropped whole rather than stripped of their tags. What
 * is left is the text between the tags, with the references that stand for a character resolved,
 * because an author quoting a page quotes what the page displayed and not how it was encoded.
 *
 * @param written the page, as text
 */
record MarkupText(String written) {

    private static final Pattern HIDDEN = Pattern.compile(
        "<(script|style)\\b[^>]*>.*?</\\1\\s*>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    private static final Pattern TAG = Pattern.compile("<[^>]*>", Pattern.DOTALL);

    private static final String SPACE = " ";

    /**
     * Reads the text the page shows.
     *
     * @return the visible text, with the markup and the hidden elements gone
     */
    String visible() {
        String bare = TAG.matcher(
            COMMENT.matcher(HIDDEN.matcher(this.written()).replaceAll(SPACE)).replaceAll(SPACE)
        ).replaceAll(SPACE);
        return new CharacterReferences(bare).resolved();
    }
}
