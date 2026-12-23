package eu.ciechanowiec.adocent.document.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Texts without a notation are given back as they stand, and every way of opening it is still found.
 */
class InlineSearchTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "", "The gate opens at nine.", "Brama otwiera się o dziewiątej.", "It costs $5, and passes cost $3.",
            "Przepustka kosztuje 5 $.\n\nDrugi akapit."
        }
    )
    void givesBackATextWithoutTheNotationAsItStands(String text) {
        assertEquals(text, AnchorDeclarations.withoutPassthrough(text));
        assertEquals(text, new ReferenceCode(text).masked());
        assertEquals(List.of(), new CrossReferences(text).all());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, textBlock = """
            See +raw+ here.|See       here.
            Zobacz ++sł++ tutaj.|Zobacz        tutaj.
            See $$raw$$ here.|See         here.
            Zobacz pass:[tu] dalej.|Zobacz           dalej.
            """
    )
    void hidesAPassthroughHoweverItOpens(String text, String hidden) {
        assertEquals(hidden, AnchorDeclarations.withoutPassthrough(text));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            See xref:gate[the gate] first.|gate
            Zobacz <<brama,bramę>> najpierw.|brama
            """
    )
    void findsAReferenceInEitherNotation(String text, String target) {
        assertEquals(
            List.of(target), new CrossReferences(text).all().stream().map(CrossReference::target).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, textBlock = """
            Run `go` now.|Run      now.
            Wpisz ``idź`` teraz.|Wpisz         teraz.
            """
    )
    void hidesCodeInEitherNotation(String text, String hidden) {
        assertEquals(hidden, new ReferenceCode(text).masked());
    }
}
