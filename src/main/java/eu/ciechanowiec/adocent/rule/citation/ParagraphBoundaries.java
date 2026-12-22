package eu.ciechanowiec.adocent.rule.citation;

import java.nio.CharBuffer;
import java.util.Collections;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where the paragraph before a position begins, asked about many positions of one text.
 *
 * <p>The answer is the one a reading of the text cut off at the position gives. A boundary that ends
 * before the position is found the same way whether the text goes on after it or not, so those are
 * found once for the whole text. Only what lies between the last of them and the position is read
 * again, because a delimiter may close at the cut that the whole text continues.
 *
 * @param text the text the paragraphs stand in
 * @param ends the offset each boundary of the whole text ends at, in ascending order
 */
record ParagraphBoundaries(String text, List<Integer> ends) {

    private static final Pattern BOUNDARY = Pattern.compile(
        "\\n\\h*\\n|(?m)^(?:[.*]+ |={1,6} )|(?m)^(?:\\+|\\|===)\\h*$"
    );

    /**
     * Keeps the offsets as an immutable list.
     */
    ParagraphBoundaries {
        ends = List.copyOf(ends);
    }

    /**
     * Finds the boundaries of a text.
     *
     * @param text the text to read
     * @return its boundaries
     */
    static ParagraphBoundaries of(String text) {
        return new ParagraphBoundaries(text, BOUNDARY.matcher(text).results().map(MatchResult::end).toList());
    }

    /**
     * Gives the end of the last boundary in the text before a position.
     *
     * @param position the offset the text is read up to
     * @return the offset the boundary ends at, or zero when there is none
     */
    int before(int position) {
        int last = this.settled(position);
        Matcher matcher = BOUNDARY.matcher(CharBuffer.wrap(this.text(), 0, position));
        boolean found = matcher.find(last);
        while (found) {
            last = matcher.end();
            found = matcher.find();
        }
        return last;
    }

    /*
     * The end of the last boundary of the whole text that ends before the position.
     */
    private int settled(int position) {
        int found = Collections.binarySearch(this.ends(), position);
        int earlier = found >= 0 ? found : -found - 1;
        return earlier == 0 ? 0 : this.ends().get(earlier - 1);
    }
}
