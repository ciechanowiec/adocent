package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.util.Collection;
import java.util.List;

/**
 * How much prose one document holds, and the readability index of that prose.
 *
 * <p>The index adds the average number of words a sentence runs to the percentage of words running
 * longer than six letters, which is the reading the specification fixes. The words are the
 * author-written words of the body sentences, so the counts and the index describe one and the same
 * prose, the prose the readability index rule compares with its cap.
 *
 * @param words     how many words the body sentences write
 * @param sentences how many body sentences the document holds
 * @param index     the readability index, or zero when the document holds no measured prose
 */
public record ProseMeasure(int words, int sentences, double index) {

    private static final int LONG_WORD = 6;

    private static final int PERCENT = 100;

    /**
     * Measures one document.
     *
     * @param parsed the parsed document to measure
     * @return the measurement of the prose of the document
     */
    public static ProseMeasure of(ParsedDocument parsed) {
        return of(List.of(parsed));
    }

    /**
     * Measures the disjoint paragraph readings of a multilingual document together.
     *
     * @param readings the language-specific readings actually checked
     * @return the combined word and sentence counts and their readability index
     */
    public static ProseMeasure of(Collection<ParsedDocument> readings) {
        int sentences = readings.stream().mapToInt(reading -> reading.document().sentences().size()).sum();
        List<String> words = readings.stream()
            .flatMap(reading -> words(reading).stream())
            .toList();
        double index = words.isEmpty() || sentences == 0 ? 0 : index(words, sentences);
        return new ProseMeasure(words.size(), sentences, index);
    }

    /**
     * Says whether the document holds prose to take an index of.
     *
     * @return whether the document writes at least one word in at least one body sentence
     */
    boolean measured() {
        return this.words() > 0 && this.sentences() > 0;
    }

    /**
     * Writes the readability index as a reader reads it.
     *
     * @return the index, with its one decimal place
     */
    String written() {
        return new RoundedMean(this.index()).written();
    }

    boolean above(int cap) {
        return new RoundedMean(this.index()).above(cap);
    }

    private static List<String> words(ParsedDocument reading) {
        WordedSpan wording = WordedSpan.of(reading);
        return reading.document().body().paragraphs().stream()
            .flatMap(
                paragraph -> words(paragraph.sentences(), wording.within(paragraph.location())).stream()
            ).toList();
    }

    private static List<String> words(Collection<Sentence> sentences, WordedSpan wording) {
        return sentences.stream()
            .map(sentence -> new ProseWords(wording.wording(sentence.span())))
            .map(ProseWords::all)
            .flatMap(List::stream)
            .toList();
    }

    private static double index(List<String> words, int sentences) {
        long lengthy = words.stream()
            .filter(word -> word.codePointCount(0, word.length()) > LONG_WORD)
            .count();
        return (double) words.size() / sentences + (double) lengthy * PERCENT / words.size();
    }
}
