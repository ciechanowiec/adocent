package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedToken;
import org.languagetool.Languages;

/**
 * An initial capital rejected only when the dictionary establishes an ordinary lowercase word.
 *
 * <p>Unknown words and any proper-name reading are retained. English names have an NNP tag. Polish
 * names retain their capitalized lemma. No clause parsing or guessed name dictionary is involved.
 *
 * @param language   the language whose existing tagger supplies word readings
 * @param vocabulary the project's exact spelling declarations
 */
public record CapitalizedWord(Language language, Vocabulary vocabulary) {

    private static final Pattern OPENING = Pattern.compile(
        "^[_*]*(\\p{Lu}[\\p{Ll}\\p{M}'\\x{2019}-]+)(?=\\s|[,.:!?]|$)"
    );

    /**
     * Identifies an unjustified initial capital, when the word has an unambiguous common reading.
     *
     * @param text the item wording, with protected content masked
     * @return the offending word, or nothing for a name or an uncertain spelling
     */
    public Optional<String> ordinary(String text) {
        String stripped = text.strip();
        return OPENING.matcher(stripped).results().findFirst()
            .filter(match -> this.vocabulary().outsideName(stripped, match.start(1), match.end(1)))
            .map(match -> match.group(1))
            .filter(word -> !this.vocabulary().fixes(word))
            .filter(this::common);
    }

    private boolean common(String word) {
        List<AnalyzedToken> capital = this.readings(word);
        return capital.stream().noneMatch(CapitalizedWord::proper)
            && this.readings(word.toLowerCase(Locale.ROOT)).stream()
                .anyMatch(token -> Optional.ofNullable(token.getPOSTag()).isPresent() && !proper(token));
    }

    private static boolean proper(AnalyzedToken token) {
        return Optional.ofNullable(token.getPOSTag()).filter(tag -> tag.startsWith("NNP")).isPresent()
            || Optional.ofNullable(token.getLemma()).filter(lemma -> !lemma.isEmpty())
                .filter(lemma -> Character.isUpperCase(lemma.codePointAt(0))).isPresent();
    }

    private List<AnalyzedToken> readings(String word) {
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(List.of(word))
                .stream().flatMap(reading -> reading.getReadings().stream()).toList();
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the capitalized word", exception);
        }
    }
}
