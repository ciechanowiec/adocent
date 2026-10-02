package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The words a document's prose writes with a capital its author chose.
 *
 * <p>A word written with a capital directly after a lowercase word, with one space between them, stands
 * where no position dictates its case: not at the start of a line, a sentence or a list item, not after a
 * colon and not inside a stretch written in title case. The document therefore writes that word as a
 * name, and a heading writing the same spelling writes the same name.
 *
 * <p>Only prose vouches for a capital. Headings, block titles and bold paragraph headers are the wording
 * whose case is judged, so they would otherwise vouch for themselves. Quoted and italic wording mentions
 * words in the case of their source, and a link label names its target in the case of that target,
 * which the run of blanks left by its masked address keeps apart from the word before it.
 *
 * @param words the exact spellings the document capitalizes by choice
 */
public record ChosenCapitals(Set<String> words) {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}'-]*");

    private static final Pattern DICTATED = Pattern.compile("^\\s*(?:=+\\s|\\.[^\\s.]).*");

    private static final Pattern SET_APART = Pattern.compile(
        "\"[^\"]*\"|__.+?__|(?<![\\p{L}\\p{N}_])_[^_]+_(?![\\p{L}\\p{N}_])|^\\s*(?:\\.+\\s+)?\\*[^*]+\\*"
    );

    private static final String SPACE = " ";

    /**
     * Copies the words so that the reading stays the reading of the document.
     */
    public ChosenCapitals {
        words = Set.copyOf(words);
    }

    /**
     * Reads the words a document's prose capitalizes by choice.
     *
     * @param parsed the document to read
     * @return the capitals the prose chose
     */
    public static ChosenCapitals of(ParsedDocument parsed) {
        return new ChosenCapitals(
            new Wording(parsed).lines().stream()
                .map(WordedLine::wording)
                .filter(wording -> !DICTATED.matcher(wording).matches())
                .map(wording -> SET_APART.matcher(wording).replaceAll(found -> SPACE.repeat(found.group().length())))
                .flatMap(ChosenCapitals::chosen)
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    @Override
    public Set<String> words() {
        return Set.copyOf(this.words);
    }

    /**
     * Says whether the prose writes a word with the capital it carries.
     *
     * @param word the word as written
     * @return whether the prose capitalizes that exact spelling by choice
     */
    public boolean contains(String word) {
        return this.words().contains(word);
    }

    private static Stream<String> chosen(String wording) {
        List<MatchResult> found = WORD.matcher(wording).results().toList();
        return IntStream.range(1, found.size())
            .filter(index -> byChoice(wording, found.get(index - 1), found.get(index)))
            .mapToObj(index -> found.get(index).group());
    }

    private static boolean byChoice(String wording, MatchResult before, MatchResult word) {
        String written = word.group();
        boolean joined = SPACE.equals(wording.substring(before.end(), word.start()));
        boolean plain = written.chars().skip(1).noneMatch(Character::isUpperCase);
        return joined && Character.isLowerCase(before.group().codePointAt(0)) && HeadingCase.capitalized(written)
            && plain;
    }
}
