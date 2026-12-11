package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.prose.ClauseShape;
import eu.ciechanowiec.adocent.document.prose.SentenceBoundaries;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.Languages;

/**
 * An introduction ending with a colon whose sentence its list items complete.
 *
 * <p>An introduction may stop where its sentence still needs words: after a subordinator, as in
 * {@code Do not apply if:}, after {@code to}, after a modal verb with nothing but adverbs or particles
 * after it, as in {@code You may also:}, or after a bare noun phrase whose list item opens on a verb
 * in the third person, as in {@code The service:} before {@code Does not store passwords.} A noun
 * phrase opening on a word that may be a verb, as in {@code Ask the clerk:}, is no such subject. Such items
 * are the rest of the sentence, so ending the introduction with a period would leave a fragment, and
 * the repair is to write the items as fragments that complete it. An introduction that is a sentence
 * of its own, as in {@code Some habits help:}, completes nothing.
 *
 * @param language the language of the document
 */
record ContinuedIntroduction(Language language) {

    private static final Set<String> ENGLISH_OPEN = Set.of(
        "if", "when", "whenever", "unless", "because", "whether", "that", "once", "until", "while", "to"
    );

    private static final Set<String> POLISH_OPEN = Set.of(
        "jeśli", "jeżeli", "gdy", "kiedy", "gdyż", "ponieważ", "że", "czy", "aby", "żeby", "bo", "zanim", "dopóki"
    );

    private static final Set<String> POLISH_MODALS = Set.of(
        "móc", "musieć", "chcieć", "powinien", "winien", "należy", "trzeba", "można", "warto"
    );

    private static final Set<String> NEGATIONS = Set.of("not", "nie");

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}']+");

    private static final Pattern POLISH_THIRD_PERSON = Pattern.compile("verb:(?:fin:(?:sg|pl):ter|praet):.*");

    /**
     * Tells whether the items complete the sentence of the introduction.
     *
     * @param introduction the wording of the introduction, ending with a colon
     * @param item         the wording of the first list item
     * @return whether the introduction stops where its sentence needs the items
     */
    boolean continues(String introduction, String item) {
        String last = SentenceBoundaries.in(introduction.strip(), this.language()).stream()
            .filter(sentence -> !sentence.isBlank()).reduce((_, sentence) -> sentence).orElse("");
        List<AnalyzedTokenReadings> words = this.words(last);
        boolean stopped = !words.isEmpty() && this.stops(words);
        boolean subject = this.subject(last, words) && this.verbal(this.words(item));
        return stopped || subject;
    }

    /*
     * A noun phrase opening on a word that may be a verb, as in "Ask the clerk:", may be an imperative
     * clause of its own, so only a phrase opening on a word with no verbal reading names a subject.
     */
    private boolean subject(String introduction, List<AnalyzedTokenReadings> words) {
        boolean verbFirst = words.stream().limit(1).anyMatch(this::verbReading);
        return !words.isEmpty() && !verbFirst && new ClauseShape(this.language()).nominal(introduction);
    }

    private boolean verbReading(AnalyzedTokenReadings word) {
        return this.language() == Language.ENGLISH ? word.hasPosTagStartingWith("VB") || word.hasPosTag("MD")
            : word.hasPosTagStartingWith("verb");
    }

    private boolean stops(List<AnalyzedTokenReadings> words) {
        return this.open(words.getLast()) || this.modal(words);
    }

    private boolean open(AnalyzedTokenReadings word) {
        Set<String> open = this.language() == Language.ENGLISH ? ENGLISH_OPEN : POLISH_OPEN;
        return open.contains(lower(word));
    }

    private boolean modal(List<AnalyzedTokenReadings> words) {
        int at = words.size() - 1;
        while (at > 0 && this.adverb(words.get(at))) {
            at -= 1;
        }
        AnalyzedTokenReadings word = words.get(at);
        return this.language() == Language.ENGLISH ? word.hasPosTag("MD")
            : POLISH_MODALS.contains(lower(word)) || word.getReadings().stream()
                .anyMatch(reading -> POLISH_MODALS.contains(reading.getLemma()));
    }

    private boolean adverb(AnalyzedTokenReadings word) {
        return this.language() == Language.ENGLISH ? word.hasPosTagStartingWith("RB")
            : word.hasPosTagStartingWith("adv") || word.hasPosTagStartingWith("qub");
    }

    private boolean verbal(List<AnalyzedTokenReadings> words) {
        List<AnalyzedTokenReadings> opening = words.stream()
            .dropWhile(word -> NEGATIONS.contains(lower(word))).limit(1).toList();
        return !opening.isEmpty() && this.thirdPerson(opening.getFirst());
    }

    private boolean thirdPerson(AnalyzedTokenReadings word) {
        return this.language() == Language.ENGLISH
            ? word.hasPosTag("VBZ") || word.hasPosTag("VBD") || word.hasPosTag("MD")
            : word.getReadings().stream().anyMatch(
                reading -> Optional.ofNullable(reading.getPOSTag())
                    .filter(tag -> POLISH_THIRD_PERSON.matcher(tag).matches()).isPresent()
            );
    }

    private List<AnalyzedTokenReadings> words(String text) {
        List<String> tokens = WORD.matcher(FootnoteMarkup.blanked(text)).results().map(MatchResult::group)
            .toList();
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(tokens);
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the wording of a list introduction", exception);
        }
    }

    private static String lower(AnalyzedTokenReadings word) {
        return word.getToken().toLowerCase(Locale.ROOT);
    }
}
