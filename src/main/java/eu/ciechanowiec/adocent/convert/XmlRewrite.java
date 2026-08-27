package eu.ciechanowiec.adocent.convert;

import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One shape of markup, rewritten wherever a part writes it.
 *
 * <p>What each match is rewritten to is decided by reading the match rather than by a replacement
 * pattern, because most of the corrections are arithmetic on a number the markup carries. Whatever the
 * decision returns is written literally, so a replacement that happens to carry a dollar sign or a
 * backslash is written as the markup it is instead of being read as a reference to the match.
 *
 * @param pattern the shape of markup to rewrite
 */
record XmlRewrite(Pattern pattern) {

    /**
     * Names one shape of markup, read across line ends the way a part writes its elements.
     *
     * @param regex the shape of markup to rewrite
     */
    XmlRewrite(String regex) {
        this(Pattern.compile(regex, Pattern.DOTALL));
    }

    /**
     * Rewrites every place a part writes the shape.
     *
     * @param text     the part to rewrite
     * @param rewriter what to write in the place of each match
     * @return the part, rewritten
     */
    String in(String text, Function<MatchResult, String> rewriter) {
        Matcher matcher = this.pattern().matcher(text);
        StringBuilder built = new StringBuilder(text.length());
        while (matcher.find()) {
            matcher.appendReplacement(built, Matcher.quoteReplacement(rewriter.apply(matcher)));
        }
        matcher.appendTail(built);
        return built.toString();
    }

    /**
     * Writes something else in the place of the first thing a part says.
     *
     * @param text    the part to rewrite
     * @param target  what to write over, taken as the literal text it is
     * @param written what to write there
     * @return the part, rewritten, or the part itself when it never says the target
     */
    static String once(String text, String target, String written) {
        int found = text.indexOf(target);
        return found < 0 ? text : text.substring(0, found) + written + text.substring(found + target.length());
    }
}
