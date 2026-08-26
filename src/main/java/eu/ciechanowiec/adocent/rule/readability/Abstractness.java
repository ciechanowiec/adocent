package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * How abstract one word is, on the graded list the JAR carries.
 *
 * <p>The grades run from nothing at all, for a word naming something a reader can point at, to a
 * hundred, for a word naming nothing a reader can picture. They are the human-rated concreteness
 * norms the previous documentation project scored its prose against, turned around so that a higher
 * figure means the harder reading, with a curated list of project vocabulary read after them so that
 * a term this project uses differently is graded as this project uses it.
 *
 * <p>Two kinds of word carry no grade on purpose. A function word carries none because the norms
 * grade it and grading it would let grammar drown out the vocabulary the rule exists to measure. A
 * word the list never met carries none because guessing at a domain term, a product name or a
 * coinage would push a sentence over a cap for wording the list simply does not know.
 *
 * @param word the word to grade, in whichever case the document wrote it
 */
record Abstractness(String word) {

    /*
     * The two files stand under the rule resources, beside the corpora the other rule groups read,
     * while the JAR Resources section of the specification lists them under embedded/readability/.
     * The names are the names the specification gives, so the listing is one move away from here.
     */
    private static final String BASE = "/rule/readability/abstractness_en.tsv";

    private static final String CURATED = "/rule/readability/abstractness_extra_en.tsv";

    private static final String FUNCTION_WORDS = "readability/function-words-en";

    private static final Pattern GRADE = Pattern.compile("\\d+");

    private static final String COMMENT = "#";

    private static final String COLUMNS = "\t";

    private static final int SIDES = 2;

    private static final List<Map.Entry<String, String>> SINGULARS = List.of(
        Map.entry("ies", "y"), Map.entry("es", ""), Map.entry("s", "")
    );

    private static final Map<String, Integer> GRADES = assembled();

    private static final Set<String> FUNCTION = Set.copyOf(
        new WordingCorpus(FUNCTION_WORDS).entries()
    );

    /**
     * Gives the grade of the word.
     *
     * @return the grade, or nothing when the word is a function word or carries no grade
     */
    Optional<Integer> grade() {
        String written = this.word().toLowerCase(Locale.ROOT);
        return Optional.of(written)
            .filter(candidate -> !FUNCTION.contains(candidate))
            .flatMap(Abstractness::graded);
    }

    /*
     * A plural is graded as the singular it inflects, tried in the order a longer ending is tried
     * before a shorter one, so that a word ending in "ies" is not read as one ending in "s".
     */
    private static Optional<Integer> graded(String written) {
        return forms(written).filter(GRADES::containsKey).findFirst().map(GRADES::get);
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

    private static Map<String, Integer> assembled() {
        return Stream.of(BASE, CURATED)
            .flatMap(Abstractness::read)
            .collect(
                Collectors.toUnmodifiableMap(
                    Map.Entry::getKey, Map.Entry::getValue, (_, later) -> later
                )
            );
    }

    /*
     * The curated list is read after the base one and writes over it, which is what makes it a list
     * of corrections rather than a second list of its own.
     */
    private static Stream<Map.Entry<String, Integer>> read(String carried) {
        return new CarriedResource(carried).text()
            .lines()
            .map(String::strip)
            .filter(line -> !line.isEmpty() && !line.startsWith(COMMENT))
            .map(Abstractness::entry)
            .flatMap(Optional::stream);
    }

    private static Optional<Map.Entry<String, Integer>> entry(String line) {
        String[] columns = line.split(COLUMNS, SIDES);
        return columns.length == SIDES && GRADE.matcher(columns[1].strip()).matches()
            ? Optional.of(
                Map.entry(
                    columns[0].strip().toLowerCase(Locale.ROOT), Integer.valueOf(columns[1].strip())
                )
            )
            : Optional.empty();
    }
}
