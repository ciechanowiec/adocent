package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.rule.EnglishText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the currency convention reads an English document.
 *
 * <p>The rule objects to an amount that writes both the dollar sign and the name of the currency,
 * and leaves alone an amount with one currency mark, including a grouped amount followed by an
 * ordinary word, which is the English counterpart of a Polish rent written as {@code 4 200 zł}.
 */
class EnglishConventionTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"The fee is $40 dollars.", "The fee is $40 USD.", "The fee is $5 US dollars."})
    void objectsToASymbolAndANameInOneAmount(String text) {
        assertEquals(1, new EnglishText(this.root).checked(new Currency(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"The fee is $40.", "The fee is 40 dollars.", "The rent is $4,200 monthly.", "The fee is 40 USD."}
    )
    void acceptsAnAmountWithOneCurrencyMark(String text) {
        assertEquals(List.of(), new EnglishText(this.root).checked(new Currency(), text), text);
    }
}
