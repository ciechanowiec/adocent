package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How a Polish heading opening with co is read.
 *
 * <p>Co opens a question, as in Co obejmuje raport, but it also begins expressions that ask nothing,
 * as in co najmniej, so a heading opening with such an expression names its topic.
 */
class InterrogativeHeadingsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"Co najmniej dwie pozycje na poziom numeracji|0", "Co obejmuje raport|1"})
    void readsCoAsAQuestionOnlyOutsideAnExpressionThatAsksNothing(String heading, int expected, @TempDir Path root) {
        String body = "== %s%n%nSekcja opisuje raport.".formatted(heading);
        assertEquals(
            expected, new LanguageText(root, Language.POLISH).checked(new InterrogativeHeadings(), body).size(), heading
        );
    }
}
