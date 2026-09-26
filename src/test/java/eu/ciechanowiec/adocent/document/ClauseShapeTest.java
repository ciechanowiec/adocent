package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bounded finite clauses never certify arbitrary grammar.
 */
class ClauseShapeTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"participants receive materials,", "the clerk receives materials", "the clerk receives materials.",
            "The report is ready."}
    )
    void recognizesEnglishFiniteClauses(String text) {
        assertTrue(new ClauseShape(Language.ENGLISH).finite(text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"uczestnicy otrzymują materiały,", "urząd wydaje decyzję", "Urząd jest gotowy."})
    void recognizesPolishFiniteClauses(String text) {
        assertTrue(new ClauseShape(Language.POLISH).finite(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"the materials participants receive,", "materials received by participants,",
            "the receiving office,", "materials that participants receive,", "New York,", "API identifiers,",
            "`itemCount`,", "training materials,"}
    )
    void preservesFragments(String text) {
        assertFalse(new ClauseShape(Language.ENGLISH).finite(text), text);
    }
}
