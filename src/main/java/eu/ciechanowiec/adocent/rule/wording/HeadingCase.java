package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The words of one heading that establish which case the heading is written in.
 *
 * <p>Both languages hold a heading to a case, and both have to decide the same question first: which
 * of the words a heading is written from say anything about its case. An acronym, an identifier and
 * a word with a capital inside it are capitalized whatever case the heading is written in, and so is
 * a word a style names as an exception, so none of them establishes anything. What is left are the
 * ordinary words, and a rule about the case of a heading reads those alone.
 *
 * <p>A name whose case is fixed and written wholly in lower case looks like an ordinary word that
 * lost its capital, so the shape of it settles nothing and the document is asked instead. A word the
 * vocabulary of the document fixes the case of is a word the project stated the spelling of, and a
 * heading writing that spelling writes the name rather than a word to be judged.
 *
 * @param wording    the heading content as a reader reads it
 * @param excepted   the words a style accepts however they are cased
 * @param vocabulary the vocabulary the document declares its own terms in
 */
public record HeadingCase(String wording, List<String> excepted, Vocabulary vocabulary) {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}'-]*");

    private static final Pattern ENDED = Pattern.compile("[?!][\\s\"'(\\[*_]*$");

    private static final Pattern QUOTED = Pattern.compile(
        "(?:^|[\\s(\\[])(?:\"[`\\s]?|'[`\\s]|\\u201E|\\u201C|\\u00AB)[*_]*$"
    );

    /**
     * Copies the exceptions so that the reading stays the reading the rule declared.
     */
    public HeadingCase {
        excepted = List.copyOf(excepted);
    }

    @Override
    public List<String> excepted() {
        return List.copyOf(this.excepted);
    }

    /**
     * Gives the words of the heading that establish which case it is written in.
     *
     * @return those words, in the order the heading writes them
     */
    public List<String> ordinary() {
        return this.words().map(MatchResult::group).toList();
    }

    /**
     * Retains the source positions of the ordinary words when complete names are recognized.
     *
     * @return the same words as {@link #ordinary()}, with their original offsets
     */
    List<MatchResult> occurrences() {
        return this.words().toList();
    }

    /**
     * Gives an ordinary word only when it actually opens the heading's visible source content.
     *
     * @param written the source content before code and names were masked
     * @return the ordinary initial word, when the heading begins with one
     */
    public Optional<String> opening(String written) {
        return this.words().filter(match -> initial(written, match.start())).map(MatchResult::group).findFirst();
    }

    /**
     * Gives the positions, among the ordinary words, of the words occurring after the heading's actual
     * opening content.
     *
     * <p>Positions rather than words are given, because a rule judging a later word may have to read the
     * ordinary words written beside it.
     *
     * @param written the source content before code and names were masked
     * @return the positions of the later ordinary words in {@link #ordinary()}, in ascending order
     */
    public List<Integer> laterIndices(String written) {
        List<MatchResult> words = this.words().toList();
        return IntStream.range(0, words.size())
            .filter(index -> !initial(written, words.get(index).start()))
            .boxed()
            .toList();
    }

    /**
     * Gives the positions, among the ordinary words, of the words opening a sentence after a question
     * mark or an exclamation mark inside the heading.
     *
     * @return those positions in {@link #ordinary()}, in ascending order
     */
    public List<Integer> reopenedIndices() {
        List<MatchResult> words = this.words().toList();
        return IntStream.range(0, words.size())
            .filter(index -> ENDED.matcher(this.wording().substring(0, words.get(index).start())).find())
            .boxed()
            .toList();
    }

    /**
     * Gives the positions, among the ordinary words, of the words directly after an opening quotation
     * mark, which open a quoted name, as {@code Rodzina} in {@code program "Rodzina 800+"} does.
     *
     * @return those positions in {@link #ordinary()}, in ascending order
     */
    public List<Integer> quotedIndices() {
        List<MatchResult> words = this.words().toList();
        return IntStream.range(0, words.size())
            .filter(index -> QUOTED.matcher(this.wording().substring(0, words.get(index).start())).find())
            .boxed()
            .toList();
    }

    private Stream<MatchResult> words() {
        return WORD.matcher(this.wording()).results()
            .filter(match -> this.vocabulary().outsideName(this.wording(), match.start(), match.end()))
            .filter(match -> !this.excepted().contains(match.group()))
            .filter(match -> !this.vocabulary().fixes(match.group()))
            .filter(match -> plain(match.group()));
    }

    private static boolean initial(String written, int offset) {
        return written.substring(0, Math.min(offset, written.length()))
            .replaceAll("(?U)\\b\\p{L}[\\p{L}\\p{N}+_-]*:[^\\s\\[]*\\[|<<[^,>]+,", "")
            .replaceAll("\\[\\[[^]]*]]|\\[#[^]]*]|[*_#]", "").isBlank();
    }

    /**
     * Says whether a word of a heading opens with a capital letter.
     *
     * @param word the word to read
     * @return whether the first letter of it is a capital
     */
    public static boolean capitalized(String word) {
        return Character.isUpperCase(word.charAt(0));
    }

    /*
     * A word written wholly in capitals is an acronym, and a word carrying a capital after its first
     * letter is an identifier or a product name. Either one is written the way it is written whatever
     * case the heading around it takes. Each part of a hyphenated compound opens on its own, so
     * E-Filing is a title-cased compound and stays an ordinary word.
     */
    private static boolean plain(String word) {
        return !word.equals(word.toUpperCase(Locale.ROOT))
            && Arrays.stream(word.split("-")).filter(part -> !part.isEmpty())
                .allMatch(part -> part.chars().skip(1).noneMatch(Character::isUpperCase));
    }
}
