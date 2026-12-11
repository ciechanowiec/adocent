package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One rejected promulgation phrase and its stable author-facing explanation.
 *
 * @param form      the literal rejected wording
 * @param reason    the wording-catalog identity of the explanation
 * @param canonical the literal correction, when the phrase has one
 */
public record PromulgationPhrase(String form, LegalProseWording reason, Optional<String> canonical) {

    /**
     * Recognizes a complete phrase with flexible spaces and no inferred inflections.
     *
     * @return the phrase's bounded pattern
     */
    public Pattern pattern() {
        String expression = Arrays.stream(this.form().split(" ")).map(Pattern::quote)
            .collect(Collectors.joining("\\s+"));
        return Pattern.compile("(?iuU)(?<![\\p{L}\\p{N}_])" + expression + "(?![\\p{L}\\p{N}_])");
    }
}
