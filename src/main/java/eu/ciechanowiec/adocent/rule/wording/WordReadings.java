package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.languagetool.AnalyzedToken;
import org.languagetool.Languages;

/**
 * The dictionary readings of single words in one language.
 *
 * <p>A reading pairs a lemma with the part-of-speech tag the dictionary of the language gives the
 * written form. A word the dictionary doesn't know has no reading with a tag, so a rule asking for
 * one reads such a word as establishing nothing.
 *
 * @param language the language whose dictionary supplies the readings
 */
public record WordReadings(Language language) {

    /**
     * Gives every tagged reading of a word, read in lowercase.
     *
     * @param word the word as written
     * @return the readings, each with a tag, or none for an unknown word
     */
    public List<AnalyzedToken> of(String word) {
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger()
                .tag(List.of(word.toLowerCase(Locale.ROOT))).stream()
                .flatMap(reading -> reading.getReadings().stream())
                .filter(token -> Optional.ofNullable(token.getPOSTag()).isPresent())
                .toList();
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the word " + word, exception);
        }
    }

    /**
     * Tells whether a word has a reading whose tag starts with a prefix and whose lemma is given.
     *
     * @param word   the word as written
     * @param prefix the start of the tag, such as {@code subst:pl}
     * @param lemma  the lemma the reading must carry
     * @return whether such a reading exists
     */
    public boolean reads(String word, String prefix, String lemma) {
        return this.of(word).stream()
            .anyMatch(token -> tagged(token, prefix) && lemma.equals(token.getLemma()));
    }

    /**
     * Tells whether a reading carries a tag starting with a prefix.
     *
     * @param token  the reading
     * @param prefix the start of the tag
     * @return whether the tag starts with the prefix
     */
    public static boolean tagged(AnalyzedToken token, String prefix) {
        return Optional.ofNullable(token.getPOSTag()).filter(tag -> tag.startsWith(prefix)).isPresent();
    }
}
