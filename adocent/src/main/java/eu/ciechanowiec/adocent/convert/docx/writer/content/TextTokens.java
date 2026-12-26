package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.SoftBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Space;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Text of the source, read as running text.
 *
 * <p>Only the space, the tab, the line feed and the carriage return separate words. A stretch of
 * them that holds a line end is read as a line end and any other stretch as one space, so a
 * no-break space and every other space character stays part of the word it stands in.
 */
@UtilityClass
public final class TextTokens {

    private static final Pattern TOKENS = Pattern.compile("[ \\t\\n\\r]+|[^ \\t\\n\\r]+");

    private static final Pattern GAP = Pattern.compile("[ \\t\\n\\r]+");

    /**
     * Reads text as running text.
     *
     * @param text the text
     * @return the words, spaces and line ends it consists of
     */
    public static Inlines of(String text) {
        List<Inline> tokens = TOKENS.matcher(text).results().map(MatchResult::group).map(TextTokens::token).toList();
        return new Inlines(tokens);
    }

    private static Inline token(String token) {
        if (!GAP.matcher(token).matches()) {
            return new Characters(token);
        }
        return token.indexOf('\n') >= 0 || token.indexOf('\r') >= 0 ? new SoftBreak() : new Space();
    }
}
