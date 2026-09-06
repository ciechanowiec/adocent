package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.api.Document;
import java.util.Arrays;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Acronyms a document introduces by writing their expanded form.
 *
 * <p>The expansion syntax is read here once for both terminology and spelling. Sharing the reading
 * means an expansion that satisfies {@code Terminology.Acronyms} also establishes that the spelling
 * of the acronym is intentional in this document.
 *
 * <p>Ordinary lowercase and mixed-case wording establishes an expansion when the initials of its
 * final words spell the acronym. Matching those initials prevents an incidental parenthesized
 * acronym from treating unrelated preceding prose as its expansion. The capitalized forms already
 * accepted by the rule keep their established interpretation.
 *
 * @param terms the acronyms the document expands
 */
public record AcronymExpansions(Set<String> terms) {

    private static final Pattern EXPANDED
        = Pattern.compile("(?:\\b[A-Z][a-z]+ )+\\(([A-Z]{3,5})\\)");

    private static final Pattern WORDS
        = Pattern.compile("\\b(\\p{L}+(?: +\\p{L}+)*) +\\(([A-Z]{3,5})\\)");

    /**
     * Keeps the terms as an immutable value.
     */
    public AcronymExpansions {
        terms = Set.copyOf(terms);
    }

    /**
     * Reads the acronym expansions from a document's author-written wording.
     *
     * @param document the document to read
     * @return the acronyms the document expands
     */
    public static AcronymExpansions of(Document document) {
        return new AcronymExpansions(
            new Wording(document).lines().stream()
                .flatMap(line -> in(line.wording()).stream())
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    /**
     * Reads the acronym expansions from one stretch of wording.
     *
     * @param wording the wording to read
     * @return the expanded acronyms
     */
    public static Set<String> in(CharSequence wording) {
        return Stream.concat(
            EXPANDED.matcher(wording).results().map(match -> match.group(1)),
            WORDS.matcher(wording).results()
                .filter(AcronymExpansions::matchingInitials)
                .map(match -> match.group(2))
        )
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean matchingInitials(MatchResult expansion) {
        String[] words = expansion.group(1).split(" +");
        String acronym = expansion.group(2);
        String initials = Arrays.stream(words)
            .skip(Math.max(0, words.length - acronym.length()))
            .map(word -> word.substring(0, 1))
            .collect(Collectors.joining());
        return initials.equalsIgnoreCase(acronym);
    }

    /**
     * Says whether the document expands one term.
     *
     * @param term the term to ask about
     * @return whether the document expands the term
     */
    public boolean contains(String term) {
        return this.terms().contains(term);
    }

    @Override
    public Set<String> terms() {
        return Set.copyOf(this.terms);
    }
}
