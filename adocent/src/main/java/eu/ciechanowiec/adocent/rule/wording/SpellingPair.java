package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.lexicon.SpellingVariants;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Two accepted spellings of one word, read as the choice a document makes between them.
 *
 * <p>The pair is matched as one expression rather than as two, so the occurrences of either spelling
 * arrive in source order. The first form chooses between accepted variants. An explicit corpus
 * preference keeps the American form authoritative when the other form belongs to another dialect.
 * Valid italic delimiters are blanked for matching without changing source positions or names.
 *
 * @param either      the expression matching whichever of the two spellings a document wrote
 * @param alternative the second spelling family, including its grammatical inflections
 * @param preferred   the American form when the pair crosses the document's required dialect
 */
public record SpellingPair(Pattern either, Pattern alternative, Optional<String> preferred) {

    /**
     * Reads every pair one corpus holds.
     *
     * @param corpus the name of the corpus
     * @return the pairs, in the order the corpus writes them
     */
    public static List<SpellingPair> all(String corpus) {
        return new LexicalCorpus(corpus).variants().stream().map(SpellingPair::of).toList();
    }

    /**
     * Finds every occurrence of this pair that departs from the choice the document made.
     *
     * @param lines      the lines of author-written wording, in the order the document writes them
     * @param message    what the rule says, with the spelling found and the spelling chosen filled in
     * @param vocabulary the exact names excluded from prose spelling choices
     * @return one finding for each departure, and none where the document wrote one spelling only
     */
    public List<Finding> inconsistent(List<WordedLine> lines, String message, Vocabulary vocabulary) {
        List<SpelledWord> spelled = lines.stream().flatMap(line -> this.on(line, vocabulary)).toList();
        return spelled.stream()
            .findFirst()
            .map(SpelledWord::spelling)
            .map(chosen -> departing(spelled, this.chosen(spelled, chosen), message))
            .orElseGet(List::of);
    }

    private static SpellingPair of(SpellingVariants entry) {
        return new SpellingPair(
            WordingCorpus.anyOf(List.of(entry.first(), entry.second()), WordingCase.ANY_SCRIPT),
            Pattern.compile(WordingCase.ANY_SCRIPT.flagged(entry.second())),
            entry.preferred() ? Optional.of(entry.second()) : Optional.empty()
        );
    }

    private String chosen(List<SpelledWord> spelled, String first) {
        return this.preferred().filter(form -> spelled.stream().anyMatch(word -> word.spelling().equals(form)))
            .orElse(first);
    }

    private Stream<SpelledWord> on(WordedLine line, Vocabulary vocabulary) {
        return this.either()
            .matcher(new TermText(line.wording()).unmarked())
            .results()
            .filter(match -> vocabulary.outsideName(line.wording(), match.start(), match.end()))
            .map(match -> new SpelledWord(line, match));
    }

    private List<Finding> departing(
        List<SpelledWord> spelled, String chosen, String message
    ) {
        return spelled.stream()
            .filter(
                word -> this.alternative().matcher(word.spelling()).matches()
                    != this.alternative().matcher(chosen).matches()
            ).map(word -> word.found(message.formatted(word.written(), chosen)))
            .toList();
    }
}
