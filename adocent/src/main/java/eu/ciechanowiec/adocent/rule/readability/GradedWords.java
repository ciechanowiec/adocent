package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Graded word lists the JAR carries, read into one map from word to grade.
 *
 * <p>Each list holds one {@code word<TAB>grade} line per word, with lines opening with {@code #}
 * holding its provenance. The lists are read in the order given, and a later list writes over an
 * earlier one, which is what makes a later list a list of corrections rather than a second list of
 * its own.
 *
 * @param resources the paths of the lists, earliest first
 */
record GradedWords(List<String> resources) {

    private static final Pattern GRADE = Pattern.compile("\\d+");

    private static final String COMMENT = "#";

    private static final String COLUMNS = "\t";

    private static final int SIDES = 2;

    /**
     * Copies the paths so that the lists stay the lists the caller named.
     */
    GradedWords {
        resources = List.copyOf(resources);
    }

    /**
     * Reads the lists into one map.
     *
     * @return the grade of every word, the later list winning where two grade one word
     */
    Map<String, Integer> assembled() {
        return this.resources().stream()
            .flatMap(carried -> new CarriedResource(carried).text().lines())
            .map(String::strip)
            .filter(line -> !line.isEmpty() && !line.startsWith(COMMENT))
            .map(GradedWords::entry)
            .flatMap(Optional::stream)
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue, (_, later) -> later));
    }

    @Override
    public List<String> resources() {
        return List.copyOf(this.resources);
    }

    private static Optional<Map.Entry<String, Integer>> entry(String line) {
        String[] columns = line.split(COLUMNS, SIDES);
        return columns.length == SIDES && GRADE.matcher(columns[1].strip()).matches()
            ? Optional.of(Map.entry(columns[0].strip().toLowerCase(Locale.ROOT), Integer.valueOf(columns[1].strip())))
            : Optional.empty();
    }
}
