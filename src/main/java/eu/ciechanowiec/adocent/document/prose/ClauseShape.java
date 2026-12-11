package eu.ciechanowiec.adocent.document.prose;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.lexicon.NounTag;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.Languages;

/**
 * Bounded dictionary evidence for finite clauses and simple noun-phrase fragments.
 *
 * <p>A fixed supplement supplies Polish finite forms missing from the dictionary, without
 * overriding known readings or guessing from word endings. Ambiguous participles and noun/verb
 * predicates do not establish a finite clause. Imperative intent, semantic completeness and
 * arbitrary syntax remain outside this recognition.
 *
 * @param language the dictionary used for the document
 */
public record ClauseShape(Language language) {

    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{M}' -]+[,.!?;:]?");

    private static final Set<String> POLISH_FINITE_ADDITIONS = Set.copyOf(
        new CarriedResource("/embedded/reading/polish-finite-verbs.txt").text().lines().toList()
    );

    private static final Set<String> RELATIVE = Set.of(
        "that", "which", "who", "whose", "whether", "when", "where",
        "if", "że", "który", "która", "które", "kiedy", "jeśli"
    );

    private static final Set<String> PRONOUNS = Set.of(
        "i", "you", "he", "she", "it", "we", "they", "this", "these",
        "those", "ja", "ty", "on", "ona", "ono", "my", "wy", "oni", "one"
    );

    private static final Set<String> PREPOSITIONS = Set.of(
        "of", "for", "in", "on", "with", "without", "from", "at",
        "w", "we", "z", "ze", "do", "dla", "na", "bez"
    );

    /**
     * Recognizes a finite predicate after an established simple nominal subject.
     *
     * @param text the wording to classify
     * @return whether the supported finite-clause form is established
     */
    public boolean finite(String text) {
        return this.predicated(text, this::finiteWord);
    }

    /**
     * Recognizes a predicate that may be finite after an established simple nominal subject.
     *
     * <p>Unlike {@link #finite(String)}, a noun/verb or participle/verb word qualifies, so callers
     * must corroborate the clause with independent evidence.
     *
     * @param text the wording to classify
     * @return whether a finite reading follows the supported subject form
     */
    public boolean possiblyFinite(String text) {
        return this.predicated(text, this::finiteReading);
    }

    private boolean predicated(String text, Predicate<AnalyzedTokenReadings> predicate) {
        String first = SentenceBoundaries.in(text, this.language()).stream()
            .filter(sentence -> !sentence.isBlank()).findFirst().orElse("");
        List<AnalyzedTokenReadings> words = this.words(first);
        return IntStream.range(1, words.size()).anyMatch(
            index -> predicate.test(words.get(index))
                && this.subject(words.subList(0, index))
        );
    }

    /**
     * Recognizes a simple dictionary-established noun phrase.
     *
     * @param text the wording to classify
     * @return whether every word belongs to the supported nominal subset
     */
    public boolean nominal(String text) {
        return this.nominalWords(this.words(text));
    }

    private boolean subject(List<AnalyzedTokenReadings> words) {
        return this.nominalWords(words) && words.stream().filter(this::head).count() == 1;
    }

    private boolean nominalWords(List<AnalyzedTokenReadings> words) {
        return !words.isEmpty() && this.head(words.getLast())
            && words.stream().allMatch(this::modifier)
            && words.stream().limit(words.size() - 1L).skip(1).noneMatch(this::finiteReading);
    }

    private boolean head(AnalyzedTokenReadings word) {
        return word.hasPosTagStartingWith(new NounTag(this.language()).prefix())
            || PRONOUNS.contains(word.getToken().toLowerCase(Locale.ROOT));
    }

    private boolean modifier(AnalyzedTokenReadings word) {
        String token = word.getToken().toLowerCase(Locale.ROOT);
        List<String> tags = this.language() == Language.ENGLISH ? List.of("JJ", "DT", "PRP$", "VBN", "VBG")
            : List.of("adj:", "ppas:", "pact:");
        boolean nominal = this.head(word) || PREPOSITIONS.contains(token) || tags.stream().anyMatch(
            word::hasPosTagStartingWith
        );
        return !RELATIVE.contains(token) && nominal;
    }

    private boolean finiteReading(AnalyzedTokenReadings word) {
        List<String> tags = this.language() == Language.ENGLISH ? List.of("VBZ", "VBP", "VBD", "MD")
            : List.of("verb:fin:", "verb:praet:");
        boolean supplemented = this.language() == Language.POLISH && word.isPosTagUnknown()
            && POLISH_FINITE_ADDITIONS.contains(word.getToken().toLowerCase(Locale.ROOT));
        return supplemented || tags.stream().anyMatch(word::hasPosTagStartingWith);
    }

    private boolean finiteWord(AnalyzedTokenReadings word) {
        List<String> ambiguous = this.language() == Language.ENGLISH ? List.of("NN", "JJ", "VBN", "VBG")
            : List.of("subst:", "adj:", "ppas:", "pact:");
        return this.finiteReading(word)
            && ambiguous.stream().noneMatch(word::hasPosTagStartingWith);
    }

    private List<AnalyzedTokenReadings> words(String text) {
        String prose = FootnoteMarkup.blanked(text).strip().replaceFirst("[,.!?;:]+$", "").strip();
        if (!WORDS.matcher(prose).matches()) {
            return List.of();
        }
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(
                List.of(prose.split("\\s+"))
            );
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the paragraph's finite-clause form", exception);
        }
    }
}
