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
 * Whether a definition's capital may belong to its sentence rather than to the name it defines.
 *
 * <p>A definition opening its sentence writes its name with a capital, as a Polish definition with to
 * usually does, so the capital may belong to the sentence rather than to the name. It may when the
 * name carries no other capital and the dictionary reads its first word, as written, as an ordinary
 * word and never as a name, unless a single-word vocabulary entry fixes its written case. So may the
 * capital of a multiword name whose first word the dictionary reads both as an ordinary word and as a
 * name. Warszawa, Limit Dnia, a word the dictionary does not know and a first word whose case the
 * vocabulary fixes keep the case they are written in. The sentence alone cannot settle the case of
 * Zlecenie or Klient, so the uses of the name inside sentences settle it.
 *
 * @param language   the document language
 * @param vocabulary the effective document vocabulary
 */
record DefinedName(Language language, Vocabulary vocabulary) {

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}]+");

    /**
     * Says whether the capital of a defined name may be the capital of its sentence.
     *
     * @param written the name as the definition writes it
     * @param opening whether the definition opens its sentence
     * @return whether the uses of the name, rather than the definition, settle its first letter
     */
    boolean sentenceInitial(String written, boolean opening) {
        boolean several = WORD.matcher(written).results().count() > 1;
        boolean undecided = opening && initialOnly(written);
        return undecided && this.unfixedFirst(written).filter(word -> this.sentenceWord(word, several)).isPresent();
    }

    private boolean sentenceWord(String word, boolean several) {
        boolean ambiguous = several && this.ambiguous(word);
        return ambiguous || this.ordinary(word);
    }

    private Optional<String> unfixedFirst(String written) {
        return WORD.matcher(written).results().findFirst().map(MatchResult::group)
            .filter(word -> !this.vocabulary().fixes(word));
    }

    private static boolean initialOnly(String written) {
        int first = written.codePointAt(0);
        return Character.isUpperCase(first)
            && written.substring(Character.charCount(first)).codePoints().noneMatch(Character::isUpperCase);
    }

    private boolean ordinary(String word) {
        List<AnalyzedToken> readings = this.readings(word);
        return readings.stream().anyMatch(reading -> lemma(reading).filter(DefinedName::lower).isPresent())
            && readings.stream().noneMatch(reading -> lemma(reading).filter(DefinedName::upper).isPresent());
    }

    private boolean ambiguous(String word) {
        List<AnalyzedToken> readings = this.readings(word);
        return readings.stream().anyMatch(reading -> lemma(reading).filter(DefinedName::lower).isPresent())
            && readings.stream().anyMatch(reading -> lemma(reading).filter(DefinedName::upper).isPresent());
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

    static String lowered(String written) {
        int first = written.codePointAt(0);
        return new String(Character.toChars(first)).toLowerCase(Locale.ROOT)
            + written.substring(Character.charCount(first));
    }
}
