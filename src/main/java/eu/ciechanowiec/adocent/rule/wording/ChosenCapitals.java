package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * which the run of blanks left by its masked address keeps apart from the word before it. The label of
 * a link to a defined name is the exception that {@link DefinitionLabels} reads.
 *
 * <p>A consecutive run of capitalized words establishes a complete name, not separate permissions for
 * each component. Only an exact occurrence of that complete name preserves all its capitals in a
 * heading. Partial names and extra adjacent words remain subject to ordinary case checks.
 *
 * <p>A reading for paragraph headers also takes a capital directly after the word that opens a sentence
 * when that word is an article, a determiner or a preposition, as {@code Defense} in {@code The Defense
 * Department approves the transfer}. Its position dictates the opening capital and nothing else, and
 * such a word does not start a stretch written in title case the way {@code Cache} starts
 * {@code Cache Invalidation Rules apply}.
 *
 * @param words the exact single-word and multiword names the document capitalizes by choice
 */
public record ChosenCapitals(Set<String> words) {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}'-]*");

    private static final Pattern DICTATED = Pattern.compile("^\\s*(?:=+\\s|\\.[^\\s.]).*");

    private static final Pattern SET_APART = Pattern.compile(
        "\"[^\"]*\"|__.+?__|(?<![\\p{L}\\p{N}_])_[^_]+_(?![\\p{L}\\p{N}_])|^\\s*(?:\\.+\\s+)?\\*[^*]+\\*"
    );

    private static final Pattern OPENING = Pattern.compile(
        "\\s*(?:(?:[.*\\-]+|\\d+\\.)\\s+)?|.*[.!?][\"')\\]]*\\s+"
    );

    private static final Map<Language, Set<String>> OPENERS = Map.of(
        Language.ENGLISH,
        Set.of(
            "a", "an", "the", "this", "that", "these", "those", "our", "your", "their", "its", "his", "her",
            "each", "every", "any", "all", "some", "in", "on", "at", "for", "from", "by", "with", "under"
        ),
        Language.POLISH,
        Set.of(
            "w", "we", "na", "do", "z", "ze", "od", "o", "po", "przy", "dla", "przez", "pod", "nad", "ten",
            "ta", "to", "te", "ci", "każdy", "każda", "każde"
        )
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
        return read(parsed, Set.of());
    }

    /**
     * Reads the words a document's prose capitalizes by choice, counting a capital after the article,
     * determiner or preposition that opens a sentence as chosen.
     *
     * @param parsed the document to read
     * @return the capitals the prose chose
     */
    public static ChosenCapitals opened(ParsedDocument parsed) {
        return read(parsed, OPENERS.getOrDefault(parsed.document().language(), Set.of()));
    }

    private static ChosenCapitals read(ParsedDocument parsed, Set<String> openers) {
        List<WordedLine> lines = new Wording(parsed).lines().stream()
            .filter(line -> !DICTATED.matcher(line.wording()).matches())
            .map(ChosenCapitals::withoutSetApart)
            .toList();
        Stream<String> prose = lines.stream().map(WordedLine::wording).flatMap(wording -> chosen(wording, openers));
        return new ChosenCapitals(
            Stream.concat(prose, new DefinitionLabels(parsed).names(lines)).collect(Collectors.toUnmodifiableSet())
        );
    }

    private static WordedLine withoutSetApart(WordedLine line) {
        SourceLine masked = line.masked();
        String wording = SET_APART.matcher(line.wording()).replaceAll(found -> SPACE.repeat(found.group().length()));
        return new WordedLine(new SourceLine(masked.path(), masked.number(), wording));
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

    /**
     * Locates complete multiword names established by prose at their original offsets.
     *
     * @param wording the heading being checked
     * @return the exact complete name occurrences
     */
    List<MatchResult> occurrences(String wording) {
        return this.words().stream().filter(word -> word.contains(SPACE))
            .flatMap(name -> TermText.complete(name, 0).matcher(wording).results())
            .toList();
    }

    private static Stream<String> chosen(String wording, Set<String> openers) {
        List<MatchResult> found = WORD.matcher(wording).results().toList();
        return IntStream.range(1, found.size())
            .filter(index -> chosenAt(wording, found.get(index - 1), found.get(index), openers))
            .mapToObj(index -> complete(wording, found, index));
    }

    private static boolean chosenAt(String wording, MatchResult before, MatchResult word, Set<String> openers) {
        return byChoice(wording, before, word) || afterOpener(wording, before, word, openers);
    }

    private static boolean afterOpener(String wording, MatchResult before, MatchResult word, Set<String> openers) {
        boolean joined = SPACE.equals(wording.substring(before.end(), word.start()));
        boolean opener = capital(before.group()) && openers.contains(before.group().toLowerCase(Locale.ROOT));
        boolean opening = OPENING.matcher(wording.substring(0, before.start())).matches();
        return joined && opener && opening && capital(word.group());
    }

    private static String complete(String wording, List<MatchResult> words, int first) {
        int until = IntStream.range(first + 1, words.size())
            .filter(
                index -> !capital(words.get(index).group())
                    || !SPACE.equals(wording.substring(words.get(index - 1).end(), words.get(index).start()))
            ).findFirst().orElse(words.size());
        return wording.substring(words.get(first).start(), words.get(until - 1).end());
    }

    private static boolean byChoice(String wording, MatchResult before, MatchResult word) {
        boolean joined = SPACE.equals(wording.substring(before.end(), word.start()));
        return joined && Character.isLowerCase(before.group().codePointAt(0)) && capital(word.group());
    }

    private static boolean capital(String word) {
        return HeadingCase.capitalized(word) && word.chars().skip(1).noneMatch(Character::isUpperCase);
    }
}
