package eu.ciechanowiec.adocent.convert.docx.writer.code;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;

/**
 * The character styles the tokens of highlighted code are set in, as adocent carries them.
 *
 * <p>Each style takes the style one Rouge token type has in the theme of the code, and every token
 * type is set in the style of the nearest type at or above it in the Rouge hierarchy that a style is
 * named for. A type with no such type above it is set as plain text of code.
 *
 * @param represented every style, in the order a document carries them, with the token type whose
 *                    style in a theme it takes
 * @param assigned    every token type a style is named for, with the identifier of that style
 */
public record TokenStyles(Map<String, String> represented, Map<String, String> assigned) {

    /**
     * The style of plain text of highlighted code.
     */
    public static final String NORMAL = "NormalTok";

    private static final String RESOURCE = "/embedded/conversion/code-tokens.txt";

    private static final String COMMENT = "#";

    private static final String SEPARATOR = ".";

    /**
     * Copies the styles so that the record holds what it was given and nothing reaches them after.
     */
    public TokenStyles {
        represented = Collections.unmodifiableMap(new LinkedHashMap<>(represented));
        assigned = Map.copyOf(assigned);
    }

    /**
     * Reads the styles adocent carries.
     *
     * @return the styles
     */
    public static TokenStyles carried() {
        List<List<String>> rows = new CarriedResource(RESOURCE).text().lines()
            .filter(line -> !line.isBlank() && !line.startsWith(COMMENT))
            .map(line -> Arrays.asList(line.strip().split(" +"))).toList();
        SequencedMap<String, String> represented = new LinkedHashMap<>();
        Map<String, String> assigned = new LinkedHashMap<>();
        rows.forEach(row -> represented.put(row.getFirst(), row.get(1)));
        rows.forEach(row -> row.subList(1, row.size()).forEach(type -> assigned.put(type, row.getFirst())));
        return new TokenStyles(represented, assigned);
    }

    /**
     * Names the style one token type is set in.
     *
     * @param type the qualified name of the token type, such as Keyword.Type
     * @return the identifier of the style
     */
    public String of(String type) {
        Optional<String> nearest = Optional.of(type);
        while (nearest.isPresent() && !this.assigned().containsKey(nearest.orElseThrow())) {
            nearest = parent(nearest.orElseThrow());
        }
        return nearest.map(this.assigned()::get).orElse(NORMAL);
    }

    private static Optional<String> parent(String type) {
        int last = type.lastIndexOf(SEPARATOR);
        return last < 0 ? Optional.empty() : Optional.of(type.substring(0, last));
    }
}
