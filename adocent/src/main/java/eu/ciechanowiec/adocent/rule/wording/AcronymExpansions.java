package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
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
 * <p>Ordinary lowercase and mixed-case wording establishes an expansion when its final words spell the
 * acronym in order, each word supplying its initial or a longer leading run of its letters, as
 * {@code identifier} supplies {@code ID} in {@code universally unique identifier}. A word may add
 * consonants from inside it, as {@code electroconvulsive therapy} spells {@code ECT}, and a single
 * word spells an acronym only that way. Matching those letters prevents an incidental parenthesized
 * acronym from treating unrelated preceding prose as its expansion. The capitalized forms already
 * accepted by the rule keep their established interpretation.
 * Hyphenated components supply letters separately, but a candidate must start at the beginning of
 * the complete compound rather than discard its earlier components.
 *
 * <p>The established form writes the full name before the acronym in parentheses, which may repeat
 * the full name's head word before the acronym, and may continue after the acronym and a comma or
 * semicolon. The variants are read too, so that the rule can name the established form: the full
 * name before {@code , or ACRONYM} or the Polish {@code , czyli ACRONYM}, or after the acronym in
 * parentheses, as in {@code GNI (gross national income)}, also after a language label such as
 * {@code ang.} or after the acronym and a comma inside the parentheses. An inline role such as
 * {@code [.abbr]#HMCTS#} is read as its content. A hyphenated acronym such as {@code OGIF-BR} is
 * spelled part by part by consecutive words of its full name.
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

    private static final String ACRONYM = "\\p{Lu}{2,5}-\\p{Lu}{1,4}|\\p{Lu}{3,5}s?";

    private static final String NAME = "\\p{L}+(?:(?:[ \t\r\n]+|-)\\p{L}+)*";

    private static final String SPACE = "[ \t\r\n]+";

    private static final String LABEL = "(?:(?:z[ \t]+)?ang\\.|łac\\.|English)" + SPACE;

    private static final String HEAD = "\\p{L}+(?:[ \t]+\\p{L}+){0,2}";

    private static final Pattern WORDS = Pattern.compile(
        "\\b(" + NAME + ")" + SPACE + "\\([ \t]*(?:(" + HEAD + ")[ \t]+)?(" + ACRONYM + ")[ \t]*(?:\\)|[,;])",
        Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern FOLDED = Pattern.compile("\\s+");

    private static final Pattern ALIAS = Pattern.compile(
        "\\b(" + NAME + ")," + SPACE + "(?:or|czyli)" + SPACE + "(" + ACRONYM + ")(?![\\p{L}\\p{N}_-])",
        Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern REVERSED = Pattern.compile(
        "(?<![\\p{L}\\p{N}_-])(" + ACRONYM + ")" + SPACE + "\\([ \t\r\n]*(?:" + LABEL + ")?(" + NAME
            + ")[ \t\r\n]*[),]",
        Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern ANNOTATED = Pattern.compile(
        "\\([ \t]*(" + ACRONYM + ")[,;]" + SPACE + "(?:" + LABEL + ")?(" + NAME + ")[ \t\r\n]*[),;]",
        Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Set<String> LINKING = Set.of(
        "and", "of", "for", "the", "in", "on", "to", "de", "i", "w", "we", "z", "ze", "na", "do", "dla", "o",
        "od", "po", "pod", "nad", "przed", "przez", "przy", "za", "u", "bez"
    );

    private static final Pattern ROLE = Pattern.compile(
        "(?U)\\[\\.[\\w-]+]#(?=[^#\\s])" + "|(?<=\\[\\.[\\w-]{1,40}]#[^#]{1,80})#"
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
        String unmarked = ROLE.matcher(
            new TermText(wording.toString().replace('\n', ' ').replace('\r', ' ')).unmarked()
        ).replaceAll(role -> " ".repeat(role.group().length()));
        return Stream.of(
            EXPANDED.matcher(unmarked).results().map(
                match -> new AcronymExpansion(
                    match.group(1), match.start(), match.start(1),
                    folded(unmarked.substring(match.start(), unmarked.lastIndexOf('(', match.start(1)))),
                    match.group(1), true
                )
            ),
            WORDS.matcher(unmarked).results().flatMap(
                match -> ordinary(
                    new Spelled(match.group(1), match.start(1), match.group(3), match.start(3)),
                    Optional.ofNullable(match.group(2)), true
                ).stream()
            ),
            ALIAS.matcher(unmarked).results().flatMap(
                match -> ordinary(
                    new Spelled(match.group(1), match.start(1), match.group(2), match.start(2)), Optional.empty(), false
                ).stream()
            ),
            Stream.concat(REVERSED.matcher(unmarked).results(), ANNOTATED.matcher(unmarked).results())
                .flatMap(match -> reversed(match).stream())
        ).flatMap(Function.identity()).distinct().toList();
    }

    private static String folded(String name) {
        return FOLDED.matcher(name.strip()).replaceAll(" ");
    }

    /*
     * The most words are tried first, so wording that spells the acronym one initial per word keeps the
     * reading it always had, and fewer words supplying longer leading runs are tried only after that.
     * Lowercase linking words inside the full name may supply no letter, and the full name may end
     * with one word that supplies none, as "injections" ends "intra-articular corticosteroid
     * injections (IACs)". A head word repeated before the acronym inside the parentheses, as "Prezes"
     * in "Prezes Urzędu Ochrony Danych Osobowych (Prezes UODO)", has to stand right before the words
     * that spell the acronym, or before linking words that lead them, and it begins the full name.
     */
    private static Optional<AcronymExpansion> ordinary(Spelled spelled, Optional<String> head, boolean direct) {
        String name = spelled.name();
        List<MatchResult> words = WORD.matcher(name).results().toList();
        List<String> heads = head.map(value -> WORD.matcher(value).results().map(MatchResult::group).toList())
            .orElse(List.of());
        List<String> parts = parts(spelled.term());
        long linking = words.stream().filter(word -> LINKING.contains(word.group())).count();
        int most = Math.toIntExact(
            Math.min(parts.stream().mapToInt(String::length).sum() + linking + 1, words.size() - heads.size())
        );
        return IntStream.iterate(most, count -> count > 0, count -> count - 1)
            .mapToObj(count -> words.subList(words.size() - count - heads.size(), words.size()))
            .filter(
                trailing -> trailing.getFirst().start() == 0 || name.charAt(trailing.getFirst().start() - 1) != '-'
            ).filter(trailing -> headed(trailing, heads))
            .filter(
                trailing -> named(
                    trailing.subList(heads.size(), trailing.size()).stream().map(MatchResult::group)
                        .dropWhile(word -> !heads.isEmpty() && LINKING.contains(word)).toList(), parts
                )
            ).findFirst()
            .map(
                trailing -> new AcronymExpansion(
                    spelled.term(), spelled.start() + trailing.getFirst().start(), spelled.offset(),
                    folded(name.substring(trailing.getFirst().start())),
                    String.join(" ", Stream.concat(heads.stream(), Stream.of(spelled.term())).toList()), direct
                )
            );
    }

    private static boolean headed(List<MatchResult> trailing, List<String> heads) {
        return IntStream.range(0, heads.size()).allMatch(index -> trailing.get(index).group().equals(heads.get(index)));
    }

    /**
     * Checks the supplied full title against letters using the ordinary acronym matching rules.
     *
     * @param name    the full title after non-title clauses have been removed
     * @param letters the abbreviation's letters without periods
     * @return whether the full title supplies these letters in order
     */
    public static boolean matches(String name, String letters) {
        List<String> words = WORD.matcher(name).results().map(MatchResult::group).toList();
        return !words.isEmpty() && named(words, List.of(letters));
    }

    private static boolean named(List<String> words, List<String> parts) {
        if (words.isEmpty()) {
            return false;
        }
        Stream<List<String>> candidates = Stream.of(words, words.subList(0, words.size() - 1));
        return candidates.filter(candidate -> !candidate.isEmpty())
            .anyMatch(candidate -> new AcronymLetters(candidate, parts, LINKING).matches());
    }

    /*
     * A full name written after its acronym is read whole. A capitalized name may leave its lowercase
     * linking words out of the acronym, as "for" is left out of "PIRA (Programme for International
     * Reading Assessment)".
     */
    private static Optional<AcronymExpansion> reversed(MatchResult match) {
        List<String> words = WORD.matcher(match.group(2)).results().map(MatchResult::group).toList();
        List<String> capitalized = words.stream().filter(word -> Character.isUpperCase(word.codePointAt(0)))
            .toList();
        List<String> parts = parts(match.group(1));
        return Stream.of(words, capitalized).filter(candidate -> !candidate.isEmpty())
            .filter(candidate -> new AcronymLetters(candidate, parts, Set.of()).matches()).findFirst()
            .map(
                _ -> new AcronymExpansion(
                    match.group(1), match.start(1), match.start(1), folded(match.group(2)), match.group(1), false
                )
            );
    }

    private static List<String> parts(String term) {
        return List.of(term.replaceFirst("s$", "").split("-"));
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

    /*
     * A full name before its acronym, both at offsets inside the wording being read.
     */
    private record Spelled(String name, int start, String term, int offset) {
    }
}
