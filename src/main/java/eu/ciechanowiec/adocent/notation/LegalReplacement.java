package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One foreign legal expression and the Polish wording supplied by the shared catalog.
 *
 * @param source      the literal expression, without inferred inflections
 * @param replacement the proposed Polish wording
 * @param note        a qualification whose stable identity belongs to the wording catalog
 */
public record LegalReplacement(String source, String replacement, Optional<LegalProseWording> note) {

    /**
     * Allows whitespace within the expression without losing its original source coordinates.
     *
     * @return the literal phrase with word boundaries
     */
    public String expression() {
        String phrase = Arrays.stream(this.source().split(" ")).map(Pattern::quote)
            .collect(Collectors.joining("\\s+"));
        return "(?<![\\p{L}\\p{M}\\p{N}_])" + phrase + "(?![\\p{L}\\p{M}\\p{N}_])";
    }
}
