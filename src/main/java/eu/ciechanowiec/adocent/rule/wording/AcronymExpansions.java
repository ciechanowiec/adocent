package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Acronyms a document introduces by writing their expanded form.
 *
 * <p>The expansion syntax is read here once for both terminology and spelling. Sharing the reading
 * means an expansion that satisfies {@code Terminology.Acronyms} also establishes that the spelling
 * of the acronym is intentional in this document.
 *
 * <p>Ordinary lowercase and mixed-case wording establishes an expansion when at least two of its
 * final words spell the acronym in order, each word supplying its initial or a longer leading run of
 * its letters, as {@code identifier} supplies {@code ID} in {@code universally unique identifier}.
 * Matching those leading letters prevents an incidental parenthesized acronym from treating
 * unrelated preceding prose as its expansion. The capitalized forms already accepted by the rule keep
 * their established interpretation.
 * Hyphenated components supply letters separately, but a candidate must start at the beginning of
 * the complete compound rather than discard its earlier components.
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

    private static final int FEWEST_WORDS = 2;

    private static final Pattern WORDS
        = Pattern.compile(
            "\\b(\\p{L}+(?:(?:[ \t\r\n]+|-)\\p{L}+)*)[ \t\r\n]+\\((\\p{Lu}{3,5}s?)\\)",
            Pattern.UNICODE_CHARACTER_CLASS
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
            EXPANDED.matcher(unmarked).results()
                .map(match -> new AcronymExpansion(match.group(1), match.start(), match.start(1))),
            WORDS.matcher(unmarked).results().flatMap(match -> ordinary(match).stream())
        ).distinct().toList();
    }

    /*
     * The most words are tried first, so wording that spells the acronym one initial per word keeps the
     * reading it always had, and fewer words supplying longer leading runs are tried only after that.
     */
    private static Optional<AcronymExpansion> ordinary(MatchResult match) {
        List<MatchResult> words = WORD.matcher(match.group(1)).results().toList();
        String acronym = match.group(2).replaceFirst("s$", "");
        int most = Math.min(acronym.length(), words.size());
        return IntStream.iterate(most, count -> count >= FEWEST_WORDS, count -> count - 1)
            .mapToObj(count -> words.subList(words.size() - count, words.size()))
            .filter(
                trailing -> trailing.getFirst().start() == 0
                    || match.group(1).charAt(trailing.getFirst().start() - 1) != '-'
            )
            .filter(trailing -> spells(trailing.stream().map(MatchResult::group).toList(), acronym))
            .findFirst()
            .map(
                trailing -> new AcronymExpansion(
                    match.group(2), match.start(1) + trailing.getFirst().start(), match.start(2)
                )
            );
    }

    /*
     * Every word supplies at least its initial, and a word may supply a longer leading run of its letters,
     * so the letters are divided among the words in order and each part is checked against the start of
     * its word.
     */
    private static boolean spells(List<String> words, String letters) {
        if (words.isEmpty()) {
            return letters.isEmpty();
        }
        String word = words.getFirst();
        List<String> rest = words.subList(1, words.size());
        return IntStream.rangeClosed(1, Math.min(word.length(), letters.length() - rest.size())).anyMatch(
            length -> word.regionMatches(true, 0, letters, 0, length) && spells(rest, letters.substring(length))
        );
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
