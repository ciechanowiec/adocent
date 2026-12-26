package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The perfect tense that a written-out {@code have} opens, the only reading in which it contracts.
 *
 * <p>{@code We have checked} contracts to {@code we've checked}, because {@code have} is the
 * auxiliary of a completed action there. {@code We have to check} states an obligation and
 * {@code we have an index} states possession, and neither contracts in ordinary American English.
 * The auxiliary reading is established by the word after {@code have}, read past adverbs such as
 * {@code not} or {@code already}, when the dictionary knows that word as a past participle. A
 * word that can be a participle is read as one, so {@code we have used cars} keeps its finding.
 * A word the dictionary doesn't know, a word in masked content, and the end of the paragraph
 * establish nothing.
 *
 * <p>Both texts are read with their valid italic delimiters blanked, so {@code we have _checked_}
 * is read as the words it shows.
 *
 * @param written the expanded original source, with valid italic delimiters blanked
 * @param wording the same-position author wording, with protected content masked and valid italic
 *                delimiters blanked
 */
record PerfectTense(String written, String wording) {

    private static final WordReadings READINGS = new WordReadings(Language.ENGLISH);

    private static final Pattern NEXT = Pattern.compile("(?U)\\G\\h*+(?:\\n\\h*+)?(\\p{L}[\\p{L}\\p{M}]*+)");

    /**
     * Reads the source and its author wording with their italic delimiters blanked.
     *
     * @param written the expanded original source
     * @param wording the same-position author wording, with protected content masked
     * @return the reading of perfect-tense auxiliaries in that text
     */
    static PerfectTense of(String written, String wording) {
        return new PerfectTense(new TermText(written).unmarked(), new TermText(wording).unmarked());
    }

    /**
     * Tells whether a past participle follows the written-out {@code have} that ends at an offset.
     *
     * @param end the zero-based offset just after {@code have} in the expanded text
     * @return whether that {@code have} opens a perfect tense
     */
    boolean after(int end) {
        Matcher next = NEXT.matcher(this.wording()).region(end, this.wording().length());
        String word = "";
        while (adverb(word) && next.find() && this.unmasked(next.start(), next.end())) {
            word = next.group(1);
        }
        return !word.isEmpty() && tagged(word, "VBN");
    }

    /*
     * Nothing read yet is passed over like an adverb, so the first word after have is always read.
     */
    private static boolean adverb(String word) {
        boolean unread = word.isEmpty();
        boolean modifying = tagged(word, "RB") && !tagged(word, "VBN");
        return unread || modifying;
    }

    private boolean unmasked(int start, int end) {
        return this.wording().substring(start, end).equals(this.written().substring(start, end));
    }

    private static boolean tagged(String word, String prefix) {
        return READINGS.of(word).stream().anyMatch(reading -> WordReadings.tagged(reading, prefix));
    }
}
