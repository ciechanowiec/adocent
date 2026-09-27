package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.languagetool.AnalyzedToken;

/**
 * How abstract one Polish word is, on the graded lists the JAR carries.
 *
 * <p>The human-rated norms of ANPW_R grade 4,670 Polish words. A second list grades further words by
 * estimate, and the human rating wins wherever both grade a word. A Polish word is written in many
 * forms and both lists hold its dictionary form, so a word the lists don't hold as written is graded
 * by the lemma the dictionary reads it as.
 *
 * <p>A function word carries no grade, as in English. The dictionary names most of them by their
 * part of speech: prepositions, conjunctions, particles, pronouns and numerals. A short list names
 * the rest, such as {@code być}, {@code mieć} and the modal verbs, whose parts of speech they share
 * with words that carry content. The noun of a multi-word preposition, such as ciągu in w ciągu or
 * podstawie in na podstawie, is a function word too, because the phrase does the work that within
 * or under does in English.
 *
 * @param word the word to grade, in whichever case and form the document wrote it
 */
record PolishAbstractness(String word) {

    private static final String HUMAN = "/embedded/readability/abstractness_pl.tsv";

    private static final String ESTIMATED = "/embedded/readability/abstractness_estimated_pl.tsv";

    private static final String FUNCTION_WORDS = "readability/function-words-pl";

    private static final Pattern FUNCTION_TAG = Pattern.compile(
        "(?:prep|conj|comp|qub|ppron12|ppron3|siebie|interp|num|brev|interj).*"
    );

    private static final Pattern GRADE = Pattern.compile("\\d+");

    private static final String COMMENT = "#";

    private static final String COLUMNS = "\t";

    private static final int SIDES = 2;

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final Map<String, Integer> GRADES = assembled();

    private static final Set<String> FUNCTION = Set.copyOf(new WordingCorpus(FUNCTION_WORDS).entries());

    private static final Set<String> PREPOSITIONS = Set.copyOf(
        new WordingCorpus("readability/complex-prepositions-pl").entries()
    );

    /**
     * Grades the words of a sentence, leaving out the noun of each multi-word preposition.
     *
     * @param words the words of the sentence, in the order they are written
     * @return the grades of the words that carry one
     */
    static List<Integer> graded(List<String> words) {
        return IntStream.range(0, words.size())
            .filter(index -> index == 0 || !preposition(words.get(index - 1), words.get(index)))
            .mapToObj(index -> new PolishAbstractness(words.get(index)).grade())
            .flatMap(Optional::stream)
            .toList();
    }

    private static boolean preposition(String before, String word) {
        return PREPOSITIONS.contains("%s %s".formatted(before, word).toLowerCase(Locale.ROOT));
    }

    /**
     * Gives the grade of the word.
     *
     * @return the grade, or nothing when the word is a function word or carries no grade
     */
    Optional<Integer> grade() {
        String written = this.word().toLowerCase(Locale.ROOT);
        List<AnalyzedToken> readings = READINGS.of(written);
        return Optional.of(written)
            .filter(candidate -> !function(candidate, readings))
            .flatMap(candidate -> listed(candidate, readings));
    }

    private static boolean function(String written, List<AnalyzedToken> readings) {
        return FUNCTION.contains(written)
            || readings.stream().anyMatch(reading -> FUNCTION.contains(lemma(reading)))
            || readings.stream().anyMatch(
                reading -> Optional.ofNullable(reading.getPOSTag()).filter(tag -> FUNCTION_TAG.matcher(tag).matches())
                    .isPresent()
            );
    }

    private static Optional<Integer> listed(String written, List<AnalyzedToken> readings) {
        return Stream.concat(Stream.of(written), readings.stream().map(PolishAbstractness::lemma))
            .filter(GRADES::containsKey)
            .findFirst()
            .map(GRADES::get);
    }

    private static String lemma(AnalyzedToken reading) {
        return WordReadings.lemma(reading).toLowerCase(Locale.ROOT);
    }

    /*
     * The human list is read after the estimated one and writes over it, so an estimate never
     * replaces a rating people gave.
     */
    private static Map<String, Integer> assembled() {
        return Stream.of(ESTIMATED, HUMAN)
            .flatMap(PolishAbstractness::read)
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue, (_, later) -> later));
    }

    private static Stream<Map.Entry<String, Integer>> read(String carried) {
        return new CarriedResource(carried).text()
            .lines()
            .map(String::strip)
            .filter(line -> !line.isEmpty() && !line.startsWith(COMMENT))
            .map(PolishAbstractness::entry)
            .flatMap(Optional::stream);
    }

    private static Optional<Map.Entry<String, Integer>> entry(String line) {
        String[] columns = line.split(COLUMNS, SIDES);
        return columns.length == SIDES && GRADE.matcher(columns[1].strip()).matches()
            ? Optional.of(Map.entry(columns[0].strip().toLowerCase(Locale.ROOT), Integer.valueOf(columns[1].strip())))
            : Optional.empty();
    }
}
