package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * One entry of a corpus of swaps: wording no document may carry, and the wording due in its place.
 *
 * <p>The entry knows how to recognize itself, so the corpus can be walked as one expression and the
 * entry that matched can be found afterwards by asking each of them. That is what lets the message
 * of a swap rule name the wording due without the walk having to carry a group for every entry.
 *
 * @param wording      the expression matching this entry, and nothing but this entry
 * @param due          the wording the document should have carried instead
 * @param replacements the bounded literal alternatives supplied by this entry alone
 */
public record WordSwap(Pattern wording, String due, List<Pattern> replacements) {

    /**
     * Retains immutable canonical alternatives.
     */
    public WordSwap {
        replacements = List.copyOf(replacements);
    }

    /**
     * Compiles the entry's own literal alternatives under its matching case policy.
     *
     * @param wording the expression recognizing the incorrect wording
     * @param due     the replacement wording, with alternatives separated by {@code or}
     */
    public WordSwap(Pattern wording, String due) {
        this(
            wording, due,
            Arrays.stream(due.split(" or ")).map(term -> TermText.complete(term, wording.flags())).toList()
        );
    }

    /**
     * Says whether a candidate lies outside this entry's own complete canonical replacements.
     *
     * @param text  the source wording
     * @param from  the first character of the candidate
     * @param until one past its last character
     * @return whether the candidate still requires correction
     */
    public boolean outsideReplacement(String text, int from, int until) {
        TermText source = new TermText(text);
        return this.replacements().stream().allMatch(term -> source.outside(term, from, until));
    }

    /**
     * Says whether some wording found in a document is this entry.
     *
     * <p>The entry is matched against the found wording where it stands in its line rather than
     * against a copy of it, so an entry that objects to a word only before some other wording can
     * still look at what follows the word it reports.
     *
     * @param text  the source wording
     * @param from  the first character of the found wording
     * @param until one past its last character
     * @return whether this entry is the one that matched it
     */
    public boolean covers(CharSequence text, int from, int until) {
        return this.wording().matcher(text).region(from, until).useTransparentBounds(true).matches();
    }
}
