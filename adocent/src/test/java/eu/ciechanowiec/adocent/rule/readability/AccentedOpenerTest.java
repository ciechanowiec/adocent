package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.ReadabilityMessage;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How the opener run reads sentences whose first letter carries an accent written as a separate mark.
 *
 * <p>Openers that differ after an accented first letter are different words in either encoding, and
 * openers that are one word still make a run, named in composed form.
 */
class AccentedOpenerTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Éclair stays. École stays. Église stays. Écran stays. Étude stays.",
            "POLISH|Żółw stoi. Źródło bije. Żaba skacze. Żyrafa je. Źrebak biega."
        }
    )
    void leavesDifferentOpenersSharingAnAccentedFirstLetterAlone(Language language, String text) {
        assertEquals(List.of(), this.checked(language, text));
        assertEquals(List.of(), this.checked(language, Normalizer.normalize(text, Normalizer.Form.NFD)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|école|École stays. École reads. École waits. École ends. École rests.",
            "POLISH|żółw|Żółw stoi. Żółw je. Żółw śpi. Żółw idzie. Żółw czeka."
        }
    )
    void reportsARunOfOneAccentedOpenerInEitherEncoding(Language language, String word, String text) {
        String message = WordingCatalog.carried().formatted(ReadabilityMessage.OPENER_RUN, language, 5, word, 4);
        assertEquals(List.of(message), this.messages(language, text));
        assertEquals(List.of(message), this.messages(language, Normalizer.normalize(text, Normalizer.Form.NFD)));
    }

    private List<String> messages(Language language, String text) {
        return this.checked(language, text).stream().map(Finding::message).toList();
    }

    private List<Finding> checked(Language language, String text) {
        OpenerRuns rule = new OpenerRuns(
            new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), language)
        );
        return new LanguageText(this.root, language).checked(rule, text);
    }
}
