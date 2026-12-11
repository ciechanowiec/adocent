package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.rule.markup.anchor.AnchoredName;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.stream.IntStream;

/**
 * One defined name, read into the words its uses are matched by.
 *
 * <p>A use is matched word by word, by the letters or the dictionary form of each word, and by what
 * joins each word to the one before it.
 *
 * @param name   the definition of the name
 * @param words  the letters of each word of the name
 * @param gaps   what joins each word after the first to the word before it
 * @param lemmas the dictionary form of each word, empty for a word that is no part of a term
 */
record DefinedWords(AnchoredName name, List<String> words, List<String> gaps, List<Optional<String>> lemmas) {

    private static final char HYPHEN = '-';

    DefinedWords {
        words = List.copyOf(words);
        gaps = List.copyOf(gaps);
        lemmas = List.copyOf(lemmas);
    }

    @Override
    public List<String> words() {
        return List.copyOf(this.words);
    }

    @Override
    public List<String> gaps() {
        return List.copyOf(this.gaps);
    }

    @Override
    public List<Optional<String>> lemmas() {
        return List.copyOf(this.lemmas);
    }

    static DefinedWords of(AnchoredName name, TermReading reading) {
        List<MatchResult> found = TermCut.WRITTEN_WORD.matcher(name.name()).results().toList();
        List<String> words = found.stream().map(word -> word.group(1)).toList();
        return new DefinedWords(
            name, words, joints(name.name(), found), words.stream().map(reading::lemma).toList()
        );
    }

    /*
     * The use starts at the given word of the line, writes every word of the name in some
     * inflection, joins them as the name does, and is a whole word at both ends.
     */
    boolean writtenAt(String text, List<MatchResult> words, List<Optional<String>> lemmas, int at) {
        int size = this.words().size();
        if (at + size > words.size()) {
            return false;
        }
        List<MatchResult> used = words.subList(at, at + size);
        boolean same = IntStream.range(0, size).allMatch(
            index -> this.same(used.get(index).group(1), lemmas.get(at + index), index)
        );
        boolean joined = joints(text, used).equals(this.gaps());
        return same && joined && whole(text, used.getFirst().start(1), used.getLast().end());
    }

    private boolean same(String written, Optional<String> lemma, int index) {
        boolean spelled = written.equalsIgnoreCase(this.words().get(index));
        return spelled || lemma.filter(form -> this.lemmas().get(index).filter(form::equals).isPresent())
            .isPresent();
    }

    /*
     * Measured from the letters of each word, so a word carrying an apostrophe and an ending
     * inside the name, as in Catalog's search, is joined otherwise than Catalog search.
     */
    private static List<String> joints(String text, List<MatchResult> words) {
        return IntStream.range(1, words.size())
            .mapToObj(index -> text.substring(words.get(index - 1).end(1), words.get(index).start(1)))
            .toList();
    }

    private static boolean whole(String text, int start, int end) {
        boolean opens = start > 1 && text.charAt(start - 1) == HYPHEN
            && Character.isLetterOrDigit(text.charAt(start - 2));
        boolean closes = end + 1 < text.length() && text.charAt(end) == HYPHEN
            && Character.isLetterOrDigit(text.charAt(end + 1));
        return !opens && !closes;
    }
}
