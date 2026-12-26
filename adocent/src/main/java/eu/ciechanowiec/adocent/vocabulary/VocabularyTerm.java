package eu.ciechanowiec.adocent.vocabulary;

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One entry of a vocabulary, and the spellings it accepts.
 *
 * <p>An entry usually accepts the one spelling it is written in. A bracketed first letter is the
 * exception and accepts two, which is what lets a word be listed once whether a sentence opens with
 * it or not.
 *
 * @param written the entry as the vocabulary file writes it
 */
public record VocabularyTerm(String written) {

    private static final Pattern BRACKETED = Pattern.compile("\\[(.)(.)](.*)");

    /**
     * Gives the spellings this entry accepts.
     *
     * @return the accepted spellings, which are two for a bracketed first letter and one otherwise
     */
    public Set<String> forms() {
        Matcher bracketed = BRACKETED.matcher(this.written());
        return bracketed.matches()
            ? Set.copyOf(
                List.of(
                    bracketed.group(1) + bracketed.group(3),
                    bracketed.group(2) + bracketed.group(3)
                )
            )
            : Set.of(this.written());
    }
}
