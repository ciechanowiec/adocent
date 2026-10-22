package eu.ciechanowiec.adocent.rule.wording;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * A Polish alternative ending written in parentheses directly behind the word it inflects.
 *
 * <p>The ending opens with a hyphen and has one to four lowercase letters, as in
 * {@code pracowałeś(-aś)} or {@code kontenera(-ów)}. It asks the reader to build a second word and
 * to pick one of the two, which is the construction an English {@code container(s)} is. A parenthesis
 * holding a whole word, as in {@code kontenera (zob. niżej)}, is a remark rather than an ending.
 *
 * <p>The objection to the construction and the grammar check that leaves it to that objection read
 * it the same way, so the reading lives here rather than in either of them.
 */
@UtilityClass
public final class OptionalEnding {

    /**
     * The group of a match that holds the parenthesized ending.
     */
    public static final int ENDING = 2;

    private static final Pattern POLISH = Pattern.compile(
        "(?<![\\p{L}\\p{N}_])(\\p{L}+)(\\(-\\p{Ll}{1,4}\\))(?![\\p{L}\\p{N}_])"
    );

    /**
     * Finds every alternative ending of a Polish text.
     *
     * @param text the text to read
     * @return each word together with its parenthesized ending, in the order they are written
     */
    public static List<MatchResult> polish(String text) {
        return POLISH.matcher(text).results().toList();
    }
}
