package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The later words of a heading or paragraph header written in sentence case.
 *
 * <p>Sentence case leaves a capital only on a name. The dictionaries can't establish which capitalized
 * words are names: they read {@code Rules}, {@code Point} and {@code Reguły} as possible names as readily
 * as {@code Turkey} or {@code Warszawy}, and reading the heading in context keeps the name reading of
 * every capital it meets. So a later word whose lowercase spelling the dictionary reads as an ordinary
 * word is an ordinary word written with a capital, unless something other than its spelling shows that
 * it names something.
 *
 * <p>Three things show that. The dictionary knows the word as a name and as nothing else, as it knows
 * {@code London} and {@code Londynu}. The document's own prose writes that spelling with a capital no
 * position dictated, as in {@code the office in Turkey}. Or the word stands directly beside a word shown
 * to be a name in either way, which keeps the capitals of a name of several words, as {@code New} in
 * {@code Access to New York}. Complete multiword names established in prose retain every component's
 * capitalization. Their words retain their positions, so recognizing a name cannot create adjacency
 * between words that stood on opposite sides of it.
 * Acronyms, identifiers, code and declared names never reach this judgement,
 * because the reading of the heading's case already leaves them out.
 *
 * <p>A language that declines its names may also accept another form of a name. A heading word then
 * keeps its capital when the dictionary gives it the same base form as a single word the prose
 * capitalizes by choice or the vocabulary declares with a capital, as {@code Ziemią} shares the base
 * form {@code ziemia} with {@code Ziemi}. A form recognized this way vouches for itself alone and not
 * for the words beside it, so a capital that stands next to it is still judged. A name of several
 * words is recognized in another form when each of its words is, in the same order, as {@code Sądu
 * Okręgowego} after {@code Sąd Okręgowy}.
 *
 * @param capital  the dictionary readings of capitalized words in the document's language
 * @param chosen   the words the document's prose capitalizes by choice
 * @param declined whether another form of a name counts, or only its exact spelling
 */
public record SentenceCase(CapitalizedWord capital, ChosenCapitals chosen, boolean declined) {

    private static final String NONE = "";

    private static final String SPACE = " ";

    /**
     * Prepares the judgement for one document.
     *
     * @param parsed     the document whose headings are judged
     * @param vocabulary the vocabulary the document declares its own terms in
     * @return the judgement, with the capitals the document's prose chose, a capital after the
     *         article, determiner or preposition that opens a sentence included
     */
    public static SentenceCase of(ParsedDocument parsed, Vocabulary vocabulary) {
        return new SentenceCase(
            new CapitalizedWord(parsed.document().language(), vocabulary), ChosenCapitals.opened(parsed), false
        );
    }

    /**
     * Prepares the judgement for one document whose language declines its names.
     *
     * @param parsed     the document whose headings are judged
     * @param vocabulary the vocabulary the document declares its own terms in
     * @return the judgement, which also accepts another form of a name the prose or the vocabulary
     *         capitalizes, a capital after the preposition or determiner that opens a sentence included
     */
    public static SentenceCase declined(ParsedDocument parsed, Vocabulary vocabulary) {
        return new SentenceCase(
            new CapitalizedWord(parsed.document().language(), vocabulary), ChosenCapitals.opened(parsed), true
        );
    }

    /**
     * Says whether every later word of a heading that has to be in lowercase is.
     *
     * @param casing  the words of the heading that establish its case
     * @param written the heading content as written, before code and names were masked
     * @return whether no later word carries a capital that neither the dictionary nor the document explains
     */
    public boolean lowered(HeadingCase casing, String written) {
        return this.lowered(casing, casing.laterIndices(written));
    }

    /**
     * Says whether every given word of a heading that has to be in lowercase is.
     *
     * @param casing the words of the heading that establish its case
     * @param later  the positions, among the ordinary words, of the words to judge
     * @return whether none of those words carries a capital that neither the dictionary nor the document
     *         explains
     */
    public boolean lowered(HeadingCase casing, List<Integer> later) {
        List<MatchResult> occurrences = casing.occurrences();
        List<MatchResult> names = this.chosen().occurrences(casing.wording());
        Set<Integer> declinedNames = this.declinedNames(casing.wording(), occurrences);
        List<String> words = casing.ordinary();
        return later.stream().noneMatch(
            index -> !covered(occurrences.get(index), names) && !declinedNames.contains(index)
                && this.misplaced(words, index)
        );
    }

    /*
     * The positions of the heading words that write a complete name of several words the prose
     * capitalizes by choice, each word in a form with the base form of the name's word at its place.
     */
    private Set<Integer> declinedNames(String wording, List<MatchResult> occurrences) {
        return this.declined() ? this.chosen().words().stream().filter(name -> name.contains(SPACE))
            .map(name -> List.of(name.split(SPACE)))
            .flatMap(
                parts -> IntStream.rangeClosed(0, occurrences.size() - parts.size())
                    .filter(first -> this.declines(wording, occurrences.subList(first, first + parts.size()), parts))
                    .boxed().flatMap(first -> IntStream.range(first, first + parts.size()).boxed())
            ).collect(Collectors.toUnmodifiableSet()) : Set.of();
    }

    private boolean declines(String wording, List<MatchResult> words, List<String> parts) {
        boolean joined = IntStream.range(1, words.size())
            .allMatch(at -> wording.substring(words.get(at - 1).end(), words.get(at).start()).isBlank());
        return joined && IntStream.range(0, parts.size()).allMatch(
            at -> HeadingCase.capitalized(words.get(at).group()) && this.inflected(words.get(at).group(), parts.get(at))
        );
    }

    private static boolean covered(MatchResult word, List<MatchResult> names) {
        return names.stream().anyMatch(name -> name.start() <= word.start() && word.end() <= name.end());
    }

    private boolean misplaced(List<String> words, int index) {
        String word = words.get(index);
        return HeadingCase.capitalized(word) && this.capital().ordinaryWord(word) && !this.explained(words, index);
    }

    private boolean explained(List<String> words, int index) {
        return this.named(words.get(index)) || this.kindred(words.get(index))
            || this.named(neighbour(words, index - 1)) || this.named(neighbour(words, index + 1));
    }

    private boolean kindred(String word) {
        return this.declined()
            && Stream.concat(this.chosen().words().stream(), this.capital().vocabulary().accepted().stream())
                .filter(name -> !name.contains(SPACE) && HeadingCase.capitalized(name))
                .anyMatch(name -> this.inflected(word, name));
    }

    /*
     * Two spellings write one word when the dictionary gives them a common base form. A spelling the
     * dictionary doesn't know is its own base form, so it writes only itself.
     */
    private boolean inflected(String word, String name) {
        Set<String> forms = this.baseForms(name);
        return this.baseForms(word).stream().anyMatch(forms::contains);
    }

    private Set<String> baseForms(String word) {
        Set<String> forms = new WordReadings(this.capital().language()).of(word).stream()
            .map(WordReadings::lemma)
            .filter(lemma -> !lemma.isEmpty())
            .map(lemma -> lemma.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
        return forms.isEmpty() ? Set.of(word.toLowerCase(Locale.ROOT)) : forms;
    }

    private boolean named(String word) {
        return !word.isEmpty() && HeadingCase.capitalized(word)
            && (this.chosen().contains(word) || this.capital().nameOnly(word));
    }

    private static String neighbour(List<String> words, int index) {
        return index >= 0 && index < words.size() ? words.get(index) : NONE;
    }
}
