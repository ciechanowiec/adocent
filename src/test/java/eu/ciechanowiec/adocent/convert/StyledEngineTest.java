package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;

/**
 * The engine the PDF styling is loaded into.
 *
 * <p>The styling is Ruby, and most of what it does it does to a PDF, which is not a thing a test can
 * read back. One thing it does is visible in every backend: it restyles each ordered list by how
 * deeply that list is nested, walking a fixed sequence of styles as it descends. A document carrying
 * nested ordered lists therefore comes back marked differently from an engine the styling reached
 * than from one it did not, and no outside program is needed to see the difference.
 *
 * <p>That is read here twice over, because the engine has two things to answer for. It has to carry
 * the styling, and it has to keep the styling to itself, since loading Ruby of this kind marks the
 * whole runtime it is loaded into and the runtime documents are read with must stay unmarked.
 */
class StyledEngineTest {

    private static final String NESTED = """
        = Title

        . First
        .. Inner
        ... Deeper
        .... Fourth
        ..... Fifth
        ...... Sixth
        ....... Seventh
        . Second
        """;

    private static final List<String> RESTYLED = List.of(
        "upperalpha", "upperroman", "lowergreek", "lowerroman", "korean-consonant", "hebrew", "cjk-decimal"
    );

    private static final List<String> PLAIN = List.of(
        "arabic", "loweralpha", "lowerroman", "upperalpha", "upperroman", "arabic", "arabic"
    );

    @Test
    void restylesEveryOrderedListByHowDeeplyThatListIsNested() {
        assertEquals(RESTYLED, styles(new StyledEngine().engine()));
    }

    @Test
    void keepsThatStylingOutOfTheEngineEveryDocumentIsReadWith() {
        assertEquals(
            List.of(RESTYLED, PLAIN),
            List.of(styles(new StyledEngine().engine()), styles(new AsciidoctorEngine()))
        );
    }

    @Test
    void restylesListsInsideATableCell() {
        String table = "= Title\n\n[cols=\"a\"]\n|===\n|\n"
            + NESTED.substring(NESTED.indexOf(". First")) + "|===\n";
        assertEquals(RESTYLED, styles(new StyledEngine().engine(), table));
    }

    /*
     * The style every ordered list of the nested document is marked with, outermost list first.
     * A rendering carrying no ordered list at all is answered with the rendering itself, so a run
     * that reads nothing reports what it read instead of quietly agreeing with an empty expectation.
     */
    private static List<String> styles(AsciidoctorEngine engine) {
        return styles(engine, NESTED);
    }

    private static List<String> styles(AsciidoctorEngine engine, String source) {
        String rendered = engine.converted(
            source, Options.builder().safe(SafeMode.UNSAFE).standalone(false).build()
        );
        Matcher marked = Pattern.compile("<ol class=\"([^\"]+)\"").matcher(rendered);
        List<String> found = new ArrayList<>();
        while (marked.find()) {
            found.add(String.valueOf(marked.group(1)));
        }
        return found.isEmpty() ? List.of(rendered) : List.copyOf(found);
    }
}
