package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/*
 * How single blocks are set on the pages, each measured against the same wording in another block.
 */
class PageLayoutTest {

    private static final double PRECISION = 1.0e-9;

    private static final String WORDING = "The gardener waters the beds before the sun is high. ".repeat(8).strip();

    @Test
    void setsANoteApartFromTheTextThatMarksIt() {
        FootnoteTexts footnotes = FootnoteTexts.in(
            List.of("Bees hum.footnote:bees[<<guide>>, p. 2: \"+a [warm] day+\".]", ". [[guide,A Garden Guide]]_Guide_")
        );
        NotedText first = NotedText.read(
            "Bees hum.footnote:bees[Seen in May.] Birds sing.footnote:[Heard.]", footnotes
        );
        assertEquals("Bees hum.[] Birds sing.[]", first.text());
        assertEquals(List.of("Seen in May.", "Heard."), first.notes());
        assertEquals(
            List.of("A Garden Guide, p. 2: \"+a [warm] day+\"."), NotedText.read("Again.footnote:bees[]", footnotes)
                .notes()
        );
        assertEquals(List.of(""), NotedText.read("Unknown.footnote:none[]", footnotes).notes());
        assertEquals(0, NotedText.read("No note.", footnotes).height(), PRECISION);
    }

    @Test
    void movesABlockToTheNextPageTogetherWithItsNotes() {
        PageFlow flow = new PageFlow();
        flow.flowing(600);
        flow.noted(50, 100);
        assertEquals(1 + 185 / PageFlow.PAGE, flow.pages(), PRECISION);
        flow.noted(50, 100);
        assertEquals(1 + 335 / PageFlow.PAGE, flow.pages(), PRECISION);
    }

    @Test
    void setsARowOfATableWithTheNotesOfItsCells() {
        String plain = "[cols=\"1,1\"]\n|===\n|Bees |Birds\n|hum |sing\n|===";
        List<String> noted = plain.replace("sing", "sing.footnote:[Heard.]").lines().toList();
        assertEquals(
            pages(plain.lines().toList()) + (15 + 35) / PageFlow.PAGE, pages(noted),
            PRECISION
        );
    }

    @Test
    void setsTheFieldsOfASourceRecordCloserThanOtherFields() {
        List<String> fields = List.of("Title:: A garden guide", "Type:: Book", "Status:: final", "");
        List<String> listed = Stream.concat(Stream.of("[horizontal.source-fields]"), fields.stream()).toList();
        assertEquals(3 * 12.6 / PageFlow.PAGE, pages(listed), PRECISION);
        assertTrue(pages(fields) > 3 * pages(listed));
    }

    @Test
    void setsAParagraphStyledAsANoteLikeANoteWrittenInline() {
        double styled = pages(List.of("[NOTE]", WORDING));
        assertEquals(pages(List.of("NOTE: " + WORDING)), styled, PRECISION);
        assertTrue(styled > pages(List.of(WORDING)));
    }

    @Test
    void givesAFieldWithoutAValueTheRoomOfItsTermAlone() {
        double bare = pages(List.of("Weather::"));
        assertTrue(bare > 0);
        assertEquals(
            bare + PageLayout.LINE / PageFlow.PAGE, pages(List.of("Weather:: sunny")), PRECISION
        );
    }

    @Test
    void setsAListingBetweenBackticksLikeOneBetweenHyphens() {
        assertEquals(pages(fenced("----")), pages(fenced("```")), PRECISION);
    }

    private static double pages(List<String> lines) {
        return new PageLayout(lines, _ -> 0, false).pages(0);
    }

    private static List<String> fenced(String fence) {
        return Stream.of(List.of(fence), Collections.nCopies(20, "call()"), List.of(fence)).flatMap(List::stream)
            .toList();
    }
}
