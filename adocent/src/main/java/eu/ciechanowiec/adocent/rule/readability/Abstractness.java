package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * How abstract one word is, on the graded lists the JAR carries.
 *
 * <p>The grades run from nothing at all, for a word naming something a reader can point at, to a
 * hundred, for a word naming nothing a reader can picture. The Glasgow Norms, in which people rated
 * words, grade the first list. A second list grades further words by estimate, and the human rating
 * wins wherever both grade a word. A third list is read after them and grades a word by the sense it
 * usually has in work documents, where a key is rarely a thing in a pocket.
 *
 * <p>Two kinds of word carry no grade on purpose. A function word carries none because the lists
 * may grade it and grading it would let grammar drown out the vocabulary the rule exists to measure. A
 * word the list never met carries none because guessing at a domain term, a product name or a
 * coinage would push a sentence over a cap for wording the list simply does not know.
 *
 * @param word the word to grade, in whichever case the document wrote it
 */
record Abstractness(String word) {

    private static final String HUMAN = "/embedded/readability/abstractness_en.tsv";

    private static final String ESTIMATED = "/embedded/readability/abstractness_estimated_en.tsv";

    private static final String WORK_SENSES = "/embedded/readability/abstractness_extra_en.tsv";

    private static final String FUNCTION_WORDS = "readability/function-words-en";

    private static final List<Map.Entry<String, String>> SINGULARS = List.of(
        Map.entry("ies", "y"), Map.entry("s", ""), Map.entry("es", "")
    );

    private static final Map<String, Integer> AT_WORK = new GradedWords(List.of(WORK_SENSES)).assembled();

    private static final Map<String, Integer> GRADES = new GradedWords(List.of(ESTIMATED, HUMAN)).assembled();

    private static final String CONTRACTED = "t";

    private static final Set<String> FUNCTION = Set.copyOf(
        new WordingCorpus(FUNCTION_WORDS).entries()
    );

    /**
     * Grades the words of a sentence, leaving out the first half of each contraction such as don't.
     *
     * @param words the words of the sentence, in the order they are written
     * @return the grades of the words that carry one
     */
    static List<Integer> graded(List<String> words) {
        return IntStream.range(0, words.size())
            .filter(index -> index + 1 == words.size() || !CONTRACTED.equals(words.get(index + 1)))
            .mapToObj(index -> new Abstractness(words.get(index)).grade())
            .flatMap(Optional::stream)
            .toList();
    }

    /**
     * Gives the grade of the word.
     *
     * @return the grade, or nothing when the word is a function word or carries no grade
     */
    Optional<Integer> grade() {
        String written = this.word().toLowerCase(Locale.ROOT);
        return Optional.of(written)
            .filter(candidate -> !FUNCTION.contains(candidate))
            .flatMap(Abstractness::listed);
    }

    /*
     * A plural is graded as the singular it inflects, tried in the order a longer ending is tried
     * before a shorter one, so that a word ending in "ies" is not read as one ending in "s". An ending in
     * "es" comes last, because most words that have it only add an "s" to an "e": rates is the plural of
     * rate and not of rat. The meaning at work is asked for in every form first.
     */
    private static Optional<Integer> listed(String written) {
        return Stream.of(AT_WORK, GRADES)
            .flatMap(list -> forms(written).filter(list::containsKey).map(list::get))
            .findFirst();
    }

    private static Stream<String> forms(String written) {
        return Stream.concat(
            Stream.of(written),
            SINGULARS.stream()
                .filter(singular -> written.endsWith(singular.getKey()))
                .map(singular -> singular(written, singular))
        );
    }

    private static String singular(String written, Map.Entry<String, String> ending) {
        return written.substring(0, written.length() - ending.getKey().length()) + ending.getValue();
    }
}
