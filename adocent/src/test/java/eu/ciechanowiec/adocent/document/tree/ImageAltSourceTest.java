package eu.ciechanowiec.adocent.document.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Source presence does not resolve values or promote unsupported syntax to proof of absence.
 */
class ImageAltSourceTest {

    private static final String LONG = "retained ".repeat(12_000).strip();

    @ParameterizedTest
    @ValueSource(
        strings = {
            "alt=\"Map\",default-alt=\"Map\"", "\"Map, inlet\",default-alt=\"marker\"",
            "'Map, inlet',default-alt=marker", "\"x=1\",default-alt=marker", "Map,default-alt=marker",
            "title=\"Caption, alt=not-a-field\",alt=Map", "alt=\"{label}\",default-alt=marker"
        }
    )
    void recognisesSupportedAuthoredFieldsWithoutReadingQuotedCommasAsSeparators(String attributes) {
        assertEquals(Optional.of(true), new ImageAltSource("image::gate.svg[" + attributes + "]").authored());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "", " ", ",title=Map", "title=\"Caption, alt=not-a-field\",default-alt=marker",
            "height=100,width=200", " , ,title=Map", "title=\"Caption\\\", alt=not-a-field\",default-alt=marker"
        }
    )
    void establishesAbsenceOnlyFromCompleteLiteralListsWithoutAnAltField(String attributes) {
        assertEquals(Optional.of(false), new ImageAltSource("image::gate.svg[" + attributes + "]").authored());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "image::gate.svg[{fields}]", "image::gate.svg[title={caption},default-alt=marker]",
            "image::gate.svg[title=\"unfinished]", "image:gate.svg[alt=Map]", "image::gate.svg[%option]"
        }
    )
    void leavesUnsupportedOrIncompleteProvenanceUnassessed(String source) {
        assertEquals(Optional.empty(), new ImageAltSource(source).authored());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"<text>, \\\" inlet\",default-alt=marker", "'<text>, \\' inlet'", "<text>", "alt=<text>"})
    void recognisesAnAuthoredFieldOfAnyLength(String attributes) {
        String written = attributes.replace("<text>", LONG);
        assertEquals(Optional.of(true), new ImageAltSource("image::gate.svg[" + written + "]").authored());
    }

    @ParameterizedTest
    @ValueSource(strings = {"title=\"<text>, alt=inner\"", "title='<text>, alt=inner'", "title=<text>"})
    void establishesAbsenceBesideAFieldOfAnyLength(String attributes) {
        String written = attributes.replace("<text>", LONG);
        assertEquals(Optional.of(false), new ImageAltSource("image::gate.svg[" + written + "]").authored());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"<text>", "'<text>"})
    void leavesAnUnclosedValueOfAnyLengthUnassessed(String attributes) {
        String written = attributes.replace("<text>", LONG);
        assertEquals(Optional.empty(), new ImageAltSource("image::gate.svg[" + written + "]").authored());
    }
}
