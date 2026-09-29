package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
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
 * <p>Valid italic delimiters are blanked before the expansion is matched. Folding a fragment's
 * line breaks to single spaces also permits wrapped italic spans without moving any character's
 * source offset. The caller supplies each native prose owner separately, so formatting cannot
 * join independent paragraphs, items or cells into an expansion.
 *
 * @param terms the acronyms the document expands
 */
public record AcronymExpansions(Set<String> terms) {

    private static final Pattern EXPANDED
        = Pattern.compile("(?:\\b\\p{Lu}\\p{Ll}+[ \t\r\n]+)+\\((\\p{Lu}{3,5}s?)\\)", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final Pattern WORDS
        = Pattern.compile(
            "\\b(\\p{L}+(?:[ \t\r\n]+\\p{L}+)*)[ \t\r\n]+\\((\\p{Lu}{3,5}s?)\\)", Pattern.UNICODE_CHARACTER_CLASS
        );

    /**
     * Keeps the terms as an immutable value.
     */
    public AcronymExpansions {
        terms = Set.copyOf(terms);
    }

    /**
     * Reads the acronym expansions from a document's author-written wording.
     *
     * @param parsed the document to read
     * @return the acronyms the document expands
     */
    public static AcronymExpansions of(ParsedDocument parsed) {
        return new AcronymExpansions(
            new AcronymOccurrences(parsed).expansions().stream().flatMap(AcronymExpansions::spellings)
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    private static Stream<String> spellings(AcronymExpansion expansion) {
        String stem = expansion.term().replaceFirst("s$", "");
        return Stream.of(stem, stem + "s");
    }

    /**
     * Reads the acronym expansions from one stretch of wording.
     *
     * @param wording the wording to read
     * @return the expanded acronyms
     */
    public static Set<String> in(CharSequence wording) {
        return located(wording).stream().map(AcronymExpansion::term).collect(Collectors.toUnmodifiableSet());
    }

    static List<AcronymExpansion> located(CharSequence wording) {
        String unmarked = new TermText(wording.toString().replace('\n', ' ').replace('\r', ' ')).unmarked();
        return Stream.concat(
            EXPANDED.matcher(unmarked).results().map(match -> expansion(match, 1)),
            WORDS.matcher(unmarked).results().filter(AcronymExpansions::matchingInitials)
                .map(match -> expansion(match, 2))
        ).distinct().toList();
    }

    private static AcronymExpansion expansion(MatchResult match, int group) {
        String before = match.group().substring(0, match.start(group) - match.start() - 1).stripTrailing();
        List<MatchResult> words = WORD.matcher(before).results().toList();
        String acronym = match.group(group).replaceFirst("s$", "");
        int first = match.start();
        if (group == 2) {
            first = match.start() + words.get(Math.max(0, words.size() - acronym.length())).start();
        }
        return new AcronymExpansion(match.group(group), first, match.start(group));
    }

    private static boolean matchingInitials(MatchResult expansion) {
        List<String> words = WORD.matcher(expansion.group(1)).results().map(MatchResult::group).toList();
        String acronym = expansion.group(2).replaceFirst("s$", "");
        String initials = words.stream()
            .skip(Math.max(0, words.size() - acronym.length()))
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
