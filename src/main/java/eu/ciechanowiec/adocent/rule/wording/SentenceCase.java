package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.regex.MatchResult;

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
 * @param capital the dictionary readings of capitalized words in the document's language
 * @param chosen  the words the document's prose capitalizes by choice
 */
public record SentenceCase(CapitalizedWord capital, ChosenCapitals chosen) {

    private static final String NONE = "";

    /**
     * Prepares the judgement for one document.
     *
     * @param parsed     the document whose headings are judged
     * @param vocabulary the vocabulary the document declares its own terms in
     * @return the judgement, with the capitals the document's prose chose
     */
    public static SentenceCase of(ParsedDocument parsed, Vocabulary vocabulary) {
        return new SentenceCase(
            new CapitalizedWord(parsed.document().language(), vocabulary), ChosenCapitals.of(parsed)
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
        List<MatchResult> occurrences = casing.occurrences();
        List<MatchResult> names = this.chosen().occurrences(casing.wording());
        List<String> words = casing.ordinary();
        return casing.laterIndices(written).stream()
            .noneMatch(index -> !covered(occurrences.get(index), names) && this.misplaced(words, index));
    }

    private static boolean covered(MatchResult word, List<MatchResult> names) {
        return names.stream().anyMatch(name -> name.start() <= word.start() && word.end() <= name.end());
    }

    private boolean misplaced(List<String> words, int index) {
        String word = words.get(index);
        return HeadingCase.capitalized(word) && this.capital().ordinaryWord(word) && !this.explained(words, index);
    }

    private boolean explained(List<String> words, int index) {
        return this.named(words.get(index)) || this.named(neighbour(words, index - 1))
            || this.named(neighbour(words, index + 1));
    }

    private boolean named(String word) {
        return !word.isEmpty() && HeadingCase.capitalized(word)
            && (this.chosen().contains(word) || this.capital().nameOnly(word));
    }

    private static String neighbour(List<String> words, int index) {
        return index >= 0 && index < words.size() ? words.get(index) : NONE;
    }
}
