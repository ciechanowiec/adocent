package eu.ciechanowiec.adocent.rule.wording;

import java.util.regex.Pattern;

/**
 * One entry of a corpus of swaps: wording no document may carry, and the wording due in its place.
 *
 * <p>The entry knows how to recognise itself, so the corpus can be walked as one expression and the
 * entry that matched can be found afterwards by asking each of them. That is what lets the message
 * of a swap rule name the wording due without the walk having to carry a group for every entry.
 *
 * @param wording the expression matching this entry, and nothing but this entry
 * @param due     the wording the document should have carried instead
 */
public record WordSwap(Pattern wording, String due) {

    /**
     * Says whether some wording found in a document is this entry.
     *
     * @param found the wording a corpus objected to
     * @return whether this entry is the one that matched it
     */
    public boolean covers(CharSequence found) {
        return this.wording().matcher(found).matches();
    }
}
