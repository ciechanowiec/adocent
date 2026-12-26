package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.LanguageToolMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A misspelled word inside a technical literal, such as {@code Dokuenty} in {@code Moje
 * Dokuenty/zus/}.
 *
 * <p>The spelling rule objects to most pieces of a file name or a path: abbreviations such as
 * {@code conf} or {@code usr}, words of the other language such as {@code server}, and names in
 * another case or without diacritics such as {@code zus} or {@code Platnik}. A piece is a misspelling
 * only when it reads as a long word of the document's language that the author got one letter
 * wrong. That holds when the piece is written in lowercase or with one capital, has at least seven
 * letters, the other language's dictionary does not accept it, and the first correction the spelling
 * rule offers differs from it by one letter added, dropped, changed, or two neighboring letters
 * swapped, and not only in case or diacritics. A shorter piece is more often an abbreviation than a
 * slip.
 */
@UtilityClass
final class LiteralTypo {

    private static final Pattern WORD = Pattern.compile("\\p{L}\\p{Ll}{6,}");

    private static final Pattern LETTERS = Pattern.compile("\\p{L}+");

    private static final Pattern MARK = Pattern.compile("\\p{M}");

    /**
     * Names the correction of a misspelled word inside a literal.
     *
     * @param written  the sentence as the sources hold it
     * @param match    a spelling objection inside a literal, located on the sentence as written
     * @param language the language of the checked text, which words the correction
     * @return the words naming the misspelling and its correction, or nothing when the piece the
     *         match covers is no misspelling
     */
    static Optional<String> of(String written, RuleMatch match, Language language) {
        String piece = written.substring(
            Math.min(match.getFromPos(), written.length()), Math.min(match.getToPos(), written.length())
        );
        return match.getSuggestedReplacements().stream().findFirst()
            .filter(correction -> WORD.matcher(piece).matches() && LETTERS.matcher(correction).matches())
            .filter(correction -> !plain(correction).equals(plain(piece)) && oneEdit(lower(piece), lower(correction)))
            .filter(_ -> !UnmarkedLanguage.otherAccepts(piece, match))
            .map(
                correction -> WordingCatalog.carried().formatted(
                    LanguageToolMessage.LITERAL_TYPO, language, piece, correction
                )
            );
    }

    private static String lower(String word) {
        return word.toLowerCase(Locale.ROOT);
    }

    private static String plain(String word) {
        String decomposed = Normalizer.normalize(lower(word), Normalizer.Form.NFD);
        return MARK.matcher(decomposed).replaceAll("").replace('ł', 'l');
    }

    /*
     * Whether one letter added, dropped or changed, or two neighboring letters swapped, turn the
     * first word into the second.
     */
    private static boolean oneEdit(String first, String second) {
        return dropped(first, second) || dropped(second, first) || changed(first, second) || swapped(first, second);
    }

    private static boolean dropped(String longer, String shorter) {
        return longer.length() == shorter.length() + 1
            && IntStream.range(0, longer.length()).anyMatch(at -> without(longer, at).equals(shorter));
    }

    private static boolean changed(String first, String second) {
        return first.length() == second.length()
            && IntStream.range(0, first.length()).anyMatch(at -> without(first, at).equals(without(second, at)));
    }

    private static boolean swapped(String first, String second) {
        return first.length() == second.length()
            && IntStream.range(1, first.length()).anyMatch(at -> swap(first, at).equals(second));
    }

    private static String without(String word, int at) {
        return word.substring(0, at) + word.substring(at + 1);
    }

    private static String swap(String word, int at) {
        StringBuilder swapped = new StringBuilder(word);
        swapped.setCharAt(at - 1, word.charAt(at));
        swapped.setCharAt(at, word.charAt(at - 1));
        return swapped.toString();
    }
}
