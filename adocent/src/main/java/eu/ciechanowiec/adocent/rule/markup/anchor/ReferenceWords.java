package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Visible reference wording for title comparison, preserving underscores inside names and technical tokens.
 */
@UtilityClass
final class ReferenceWords {

    private static final Pattern STYLE = Pattern.compile(
        "(?s)(?<![\\p{L}\\p{N}\\\\])([*_`]+)(\\S(?:.*?\\S)?)\\1(?![\\p{L}\\p{N}])"
    );

    /**
     * Folds source wrapping and ordinary inline styling while preserving the destination's words.
     *
     * @param text rendered or source inline wording
     * @return plain comparable wording
     */
    static String plain(String text) {
        String visible = new CharacterReferences(text.replaceAll("<[^>]*>", "")).resolved();
        return STYLE.matcher(visible).replaceAll("$2").replace("\\]", "]")
            .replaceAll("\\s+", " ").strip();
    }
}
