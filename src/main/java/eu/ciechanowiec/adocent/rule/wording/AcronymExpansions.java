package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
import java.util.Locale;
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
 * <p>The full name may also precede {@code , or ACRONYM} or the Polish {@code , czyli ACRONYM}, or
 * follow the acronym in parentheses, as in {@code GNI (gross national income)}, also after a language
 * label such as {@code ang.} or after the acronym and a comma inside the parentheses. An inline role
 * such as {@code [.abbr]#HMCTS#} is read as its content. Parentheses that
 * follow the full name may continue after the acronym and a comma or semicolon. A hyphenated acronym
 * such as {@code OGIF-BR} is spelled part by part by consecutive words of its full name.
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

    private static final Pattern WORDS = Pattern.compile(
        "\\b(" + NAME + ")" + SPACE + "\\([ \t]*(" + ACRONYM + ")[ \t]*(?:\\)|[,;])", Pattern.UNICODE_CHARACTER_CLASS
    );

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
        "and", "of", "for", "the", "in", "on", "to", "de", "i", "w", "z", "na", "do", "dla", "o", "ze"
    );

    private static final Pattern ROLE = Pattern.compile(
        "\\[\\.[\\w-]+\\]#(?=[^#\\s])" + "|(?<=\\[\\.[\\w-]{1,40}\\]#[^#]{1,80})#"
    );

    private static final String VOWELS = "aąeęioóuy";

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
            EXPANDED.matcher(unmarked).results()
                .map(match -> new AcronymExpansion(match.group(1), match.start(), match.start(1))),
            Stream.concat(WORDS.matcher(unmarked).results(), ALIAS.matcher(unmarked).results()).flatMap(
                match -> ordinary(match.group(1), match.start(1), match.group(2), match.start(2)).stream()
            ),
            Stream.concat(REVERSED.matcher(unmarked).results(), ANNOTATED.matcher(unmarked).results())
                .flatMap(match -> reversed(match).stream())
        ).flatMap(Function.identity()).distinct().toList();
    }

    /*
     * The most words are tried first, so wording that spells the acronym one initial per word keeps the
     * reading it always had, and fewer words supplying longer leading runs are tried only after that.
     * Lowercase linking words inside the full name may supply no letter, and the full name may end
     * with one word that supplies none, as "injections" ends "intra-articular corticosteroid
     * injections (IACs)".
     */
    private static Optional<AcronymExpansion> ordinary(String name, int start, String term, int offset) {
        List<MatchResult> words = WORD.matcher(name).results().toList();
        List<String> parts = parts(term);
        long linking = words.stream().filter(word -> LINKING.contains(word.group())).count();
        int most = Math.toIntExact(
            Math.min(parts.stream().mapToInt(String::length).sum() + linking + 1, words.size())
        );
        return IntStream.iterate(most, count -> count > 0, count -> count - 1)
            .mapToObj(count -> words.subList(words.size() - count, words.size()))
            .filter(
                trailing -> trailing.getFirst().start() == 0 || name.charAt(trailing.getFirst().start() - 1) != '-'
            ).filter(trailing -> named(trailing.stream().map(MatchResult::group).toList(), parts))
            .findFirst()
            .map(trailing -> new AcronymExpansion(term, start + trailing.getFirst().start(), offset));
    }

    private static boolean named(List<String> words, List<String> parts) {
        return Stream.of(words, words.subList(0, words.size() - 1)).filter(candidate -> !candidate.isEmpty())
            .flatMap(AcronymExpansions::linked).anyMatch(candidate -> spells(candidate, parts));
    }

    /*
     * Every selection of the interior linking words is left out in turn, so a linking word may still
     * supply its initial, as "of" may in "Bank of America".
     */
    private static Stream<List<String>> linked(List<String> words) {
        List<Integer> interior = IntStream.range(1, words.size() - 1)
            .filter(index -> LINKING.contains(words.get(index))).boxed().toList();
        return IntStream.range(0, 1 << interior.size()).mapToObj(
            selection -> IntStream.range(0, words.size()).filter(
                index -> !interior.contains(index) || (selection & (1 << interior.indexOf(index))) == 0
            ).mapToObj(words::get).toList()
        );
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
            .filter(candidate -> spells(candidate, parts)).findFirst()
            .map(_ -> new AcronymExpansion(match.group(1), match.start(1), match.start(1)));
    }

    private static List<String> parts(String term) {
        return List.of(term.replaceFirst("s$", "").split("-"));
    }

    /*
     * The parts of a hyphenated acronym are spelled by consecutive groups of words, in order. A single
     * word spells an acronym only with a letter from inside it, because its leading letters alone
     * shorten the word rather than stand for a name.
     */
    private static boolean spells(List<String> words, List<String> parts) {
        if (words.size() == 1) {
            String word = words.getFirst();
            String letters = parts.getFirst();
            return parts.size() == 1 && supplied(words, letters)
                && !word.regionMatches(true, 0, letters, 0, letters.length());
        }
        return divided(words, parts);
    }

    private static boolean divided(List<String> words, List<String> parts) {
        if (parts.size() == 1) {
            return supplied(words, parts.getFirst());
        }
        return IntStream.range(1, words.size()).anyMatch(
            count -> supplied(words.subList(0, count), parts.getFirst())
                && divided(words.subList(count, words.size()), parts.subList(1, parts.size()))
        );
    }

    /*
     * Every word supplies at least its initial, so the letters are divided among the words in order and
     * each part is checked against its word.
     */
    private static boolean supplied(List<String> words, String letters) {
        if (words.isEmpty()) {
            return letters.isEmpty();
        }
        String word = words.getFirst();
        List<String> rest = words.subList(1, words.size());
        return IntStream.rangeClosed(1, letters.length() - rest.size()).anyMatch(
            length -> supplies(word, letters.substring(0, length)) && supplied(rest, letters.substring(length))
        );
    }

    /*
     * A word supplies its initial or a longer leading run of its letters, followed by consonants taken in
     * order from inside it, as "electroconvulsive" supplies "EC" and "chlorofluorocarbons" supplies "CFC".
     * A vowel inside a word is not taken, so "unique" cannot supply both letters of "UU".
     */
    private static boolean supplies(String word, String letters) {
        return IntStream.rangeClosed(1, Math.min(word.length(), letters.length()))
            .filter(run -> word.regionMatches(true, 0, letters, 0, run))
            .anyMatch(run -> inside(word.substring(run), letters.substring(run)));
    }

    private static boolean inside(String word, String letters) {
        if (letters.isEmpty()) {
            return true;
        }
        String letter = letters.substring(0, 1).toLowerCase(Locale.ROOT);
        int found = word.toLowerCase(Locale.ROOT).indexOf(letter);
        return !VOWELS.contains(letter) && found >= 0 && inside(word.substring(found + 1), letters.substring(1));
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
