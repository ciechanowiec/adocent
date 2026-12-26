package eu.ciechanowiec.adocent.document.expansion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The attribute list of an include directive read on its own.
 *
 * <p>What a list asks for is settled here rather than through a parse, because the list is a grammar
 * of its own and the parse around it answers only whether the lines that arrived were the lines the
 * directive named. A list is written by hand, so it holds the things hand-written text holds: an
 * attribute standing alone with no value, a value quoted because it carries a comma of its own, a
 * range left open at the upper end. Each of those changes which lines the document contains.
 */
class IncludeSelectionTest {

    private static final String TAGS = "tags";

    private static final List<String> FIVE_LINES = List.of("one", "two", "three", "four", "five");

    /*
     * A comma separates one attribute from the next, which is why a value holding a comma has to be
     * quoted. Reading the quotes as part of the value would leave a tag name nothing matches.
     */
    @Test
    void readsAQuotedValueAsTheOneValueItsQuotesEnclose() {
        assertEquals(
            Map.of(TAGS, "first,second"), IncludeSelection.of("tags=\"first,second\"").attributes()
        );
    }

    @Test
    void readsASingleQuotedValueTheSameWayAsADoubleQuotedOne() {
        assertEquals(Map.of(TAGS, "first,second"), IncludeSelection.of("tags='first,second'").attributes());
    }

    /*
     * An attribute standing alone carries no value, and what matters is that it is read as the
     * attribute it names rather than as a value of the one before it.
     */
    @Test
    void readsAnAttributeWrittenWithoutAValue() {
        assertEquals(Map.of("opts", "", TAGS, "first"), IncludeSelection.of("opts,tags=first").attributes());
    }

    @Test
    void honoursAnAttributeThatChangesOnlyHowTheTakenLinesRead() {
        assertEquals(Optional.empty(), IncludeSelection.of("leveloffset=+1,indent=0").unsupported());
    }

    @Test
    void refusesALineRangeItCannotHonour() {
        assertEquals(
            Optional.of("is asked for with the unsupported include line range 2..end"),
            IncludeSelection.of("lines=2..end").unsupported()
        );
    }

    /*
     * A range closed at both ends leaves out the lines after it, which is what tells it apart from the
     * open range that runs to the end of the file.
     */
    @Test
    void takesOnlyTheLinesInsideARangeClosedAtBothEnds() {
        assertEquals(List.of(2, 3), IncludeSelection.of("lines=2..3").numbers(FIVE_LINES));
    }

    @Test
    void takesEveryLineOfAFileTheDirectiveAsksForWhole() {
        assertEquals(List.of(1, 2, 3, 4, 5), IncludeSelection.of("").numbers(FIVE_LINES));
    }

    /*
     * Two ranges written in one attribute are read as two, and a line named by either is taken.
     */
    @Test
    void takesTheLinesOfEveryRangeTheAttributeNames() {
        assertEquals(List.of(1, 4, 5), IncludeSelection.of("lines=1;4..-1").numbers(FIVE_LINES));
    }

    @Test
    void takesNoLineOfAFileHoldingNoneOfTheNamedRegions() {
        assertTrue(IncludeSelection.of("tag=absent").numbers(FIVE_LINES).isEmpty());
    }
}
