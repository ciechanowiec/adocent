package eu.ciechanowiec.adocent.rule.readability;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The longest run of sentences that open with one and the same word.
 *
 * <p>A run is counted over sentences standing next to each other, so two sentences opening with the
 * same word with a third between them are two runs of one rather than a run of two. A sentence that
 * opens with no word at all ends whatever run it stands in, because there is no word for the next
 * sentence to repeat.
 *
 * @param length how many sentences in a row opened with the word
 * @param word   the word they opened with, in lower case
 */
record OpenerRun(int length, String word) {

    private static final int ALONE = 1;

    /**
     * Finds the longest run among the openers of one paragraph.
     *
     * @param openers the opening word of each sentence, in the order the sentences are written
     * @return the longest run, which is one sentence long when no two openers repeat
     */
    static OpenerRun longest(List<String> openers) {
        return IntStream.range(0, openers.size())
            .mapToObj(at -> new OpenerRun(run(openers, at), openers.get(at)))
            .filter(candidate -> candidate.length() > ALONE)
            .max(Comparator.comparingInt(OpenerRun::length))
            .orElseGet(() -> new OpenerRun(ALONE, ""));
    }

    /*
     * The run one sentence stands at the end of is counted backwards from it, and a sentence opening
     * with no word at all stands alone, because there is no word for the sentence before it to have
     * repeated.
     */
    private static int run(List<String> openers, int last) {
        String opener = openers.get(last);
        return opener.isEmpty() ? ALONE : Math.toIntExact(
            IntStream.rangeClosed(0, last)
                .map(counted -> last - counted)
                .takeWhile(at -> openers.get(at).equals(opener))
                .count()
        );
    }
}
