package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedToken;
import org.languagetool.Languages;

/**
 * The name a definition establishes, read apart from the capital its sentence gives it.
 *
 * <p>A definition opening its sentence writes its name with a capital, as a Polish definition with to
 * usually does, so the capital may belong to the sentence rather than to the name. It is read as the
 * sentence's when the name carries no other capital and the dictionary reads its first word, as written,
 * as an ordinary word and never as a name, unless a single-word vocabulary entry fixes its written
 * case. Zlecenie is therefore established as zlecenie, while Warszawa, Limit Dnia, a word the dictionary
 * does not know and a first word whose case the vocabulary fixes keep the case they are written in.
 *
 * @param language   the document language
 * @param vocabulary the effective document vocabulary
 */
record DefinedName(Language language, Vocabulary vocabulary) {

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}]+");

    /**
     * Gives the name the definition establishes.
     *
     * @param written the name as the definition writes it
     * @param opening whether the definition opens its sentence
     * @return the name, its first letter lowered when the capital is the sentence's
     */
    String established(String written, boolean opening) {
        return opening && this.sentenceCapital(written) ? lowered(written) : written;
    }

    private boolean sentenceCapital(String written) {
        int first = written.codePointAt(0);
        boolean initialOnly = Character.isUpperCase(first)
            && written.substring(Character.charCount(first)).codePoints().noneMatch(Character::isUpperCase);
        return initialOnly && WORD.matcher(written).results().findFirst().map(MatchResult::group)
            .filter(word -> !this.vocabulary().fixes(word)).filter(this::ordinary).isPresent();
    }

    private boolean ordinary(String word) {
        List<AnalyzedToken> readings = this.readings(word);
        return readings.stream().anyMatch(reading -> lemma(reading).filter(DefinedName::lower).isPresent())
            && readings.stream().noneMatch(reading -> lemma(reading).filter(DefinedName::upper).isPresent());
    }

    private List<AnalyzedToken> readings(String word) {
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(List.of(word))
                .getFirst().getReadings();
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the defined name %s".formatted(word), exception);
        }
    }

    private static Optional<String> lemma(AnalyzedToken reading) {
        return Optional.ofNullable(reading.getLemma()).filter(lemma -> !lemma.isEmpty());
    }

    private static boolean lower(String lemma) {
        return Character.isLowerCase(lemma.codePointAt(0));
    }

    private static boolean upper(String lemma) {
        return Character.isUpperCase(lemma.codePointAt(0));
    }

    private static String lowered(String written) {
        int first = written.codePointAt(0);
        return new String(Character.toChars(first)).toLowerCase(Locale.ROOT)
            + written.substring(Character.charCount(first));
    }
}
