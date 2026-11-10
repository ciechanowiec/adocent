package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The set of spellings one document declares as its own.
 *
 * <p>The vocabulary is a set of spellings rather than of entries, because a bracketed first letter
 * is two spellings written once. Asking it about a word is therefore an exact lookup, and a word
 * that differs in case from an entry that did not offer that case is not in the vocabulary.
 *
 * @param accepted every spelling the assembled vocabulary accepts
 */
public record Vocabulary(Set<String> accepted) {

    private static final String SPACE = " ";

    /*
     * Room for the names of the largest vocabularies, which every spelling finding is matched against,
     * while a preview open while the vocabulary is edited cannot gather names without end.
     */
    private static final int NAMES = 4096;

    private static final BoundedMemory<String, Pattern> NAME_PATTERNS = new BoundedMemory<>(NAMES);

    /**
     * Copies the spellings so that the vocabulary stays the vocabulary it was assembled as.
     */
    public Vocabulary {
        accepted = Set.copyOf(accepted);
    }

    @Override
    public Set<String> accepted() {
        return Set.copyOf(this.accepted);
    }

    /**
     * Says whether the vocabulary accepts a word.
     *
     * @param word the word a spelling rule objected to
     * @return whether the vocabulary accepts that spelling
     */
    public boolean accepts(String word) {
        return this.accepted().contains(word);
    }

    /**
     * Gives the exact multiword names and article-and-name phrases this vocabulary declares.
     *
     * <p>A single-word entry remains a spelling and case declaration. Whitespace is what makes an
     * entry a phrase whose components are accepted only together at the place the complete phrase
     * is written.
     *
     * @return every accepted form that is a multiword phrase
     */
    public Set<String> names() {
        return this.accepted()
            .stream()
            .filter(term -> term.contains(SPACE))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Says whether a stretch of wording stands outside every exact declared multiword phrase.
     *
     * <p>The offsets are zero based and the end is exclusive, like a regular-expression match. A
     * component written elsewhere is outside: only an occurrence of the complete, case-sensitive
     * phrase at term boundaries covers it. Paired single or double underscores may enclose a
     * longer italic span containing the name. Escaped delimiters and underscores inside a larger
     * token do not establish those boundaries.
     *
     * @param wording the author wording to search
     * @param from    the first character of the stretch
     * @param until   one past the last character of the stretch
     * @return whether no declared name fully contains the stretch
     */
    public boolean outsideName(CharSequence wording, int from, int until) {
        TermText text = new TermText(wording.toString());
        return this.names()
            .stream()
            .allMatch(name -> text.outside(exact(name), from, until));
    }

    /**
     * Finds every occurrence of every exact declared multiword phrase in one wording.
     *
     * <p>A rule asking about many stretches of one wording finds the phrases once here and asks
     * {@link TermText#outside(List, int, int)} about each stretch, which answers as
     * {@link #outsideName(CharSequence, int, int)} does without reading the whole wording once per
     * stretch and phrase.
     *
     * @param text the author wording to search
     * @return the occurrences of the phrases in the unmarked wording, phrase by phrase
     */
    public List<MatchResult> nameOccurrences(TermText text) {
        return this.names()
            .stream()
            .flatMap(name -> exact(name).matcher(text.unmarked()).results())
            .toList();
    }

    /**
     * Checks spelling containment in every exact entry, including punctuation-separated names.
     *
     * @param wording the author wording
     * @param from    the first character of the spelling finding
     * @param until   one past its last character
     * @return whether no complete declared spelling covers the finding
     */
    public boolean outsideSpelling(String wording, int from, int until) {
        TermText text = new TermText(wording);
        return this.accepted().stream().allMatch(term -> text.outside(exact(term), from, until));
    }

    private static Pattern exact(String name) {
        return NAME_PATTERNS.recalled(
            name, term -> term.contains(SPACE) ? TermText.bounded(term, 0) : TermText.complete(term, 0)
        );
    }

    /**
     * Says whether the vocabulary fixes the case a word is written in.
     *
     * <p>An entry written in one case is the project stating that the word it names has one correct
     * spelling, which is what a name does and what an ordinary word does not. An entry offering both
     * cases of its first letter states the opposite, so a word the vocabulary accepts either way has
     * its case fixed by nothing and is read like any word the vocabulary never heard of. A rule
     * about the case of a word asks this rather than whether the vocabulary accepts the word, so a
     * term listed to be spelled correctly does not also stop the case of it being read.
     *
     * @param word the word to ask about, written as the document writes it
     * @return whether the vocabulary accepts this spelling and no other case of it
     */
    public boolean fixes(String word) {
        return !word.contains(SPACE) && this.accepts(word) && !this.accepts(otherCase(word));
    }

    /*
     * The first letter is the only one an entry may offer in two cases, so it is the only one the
     * counterpart of a spelling differs in. A word opening with no letter has no counterpart, and
     * yields itself here so that the vocabulary is read as fixing nothing about it.
     */
    private static String otherCase(String word) {
        return word.isEmpty() ? word : flipped(word.charAt(0)) + word.substring(1);
    }

    private static String flipped(char first) {
        return String.valueOf(
            Character.isUpperCase(first) ? Character.toLowerCase(first) : Character.toUpperCase(first)
        );
    }
}
