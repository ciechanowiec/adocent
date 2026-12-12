package eu.ciechanowiec.adocent.convert.docx.writer.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Footnote;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Formatted;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.LineBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.SoftBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Space;
import eu.ciechanowiec.adocent.convert.docx.writer.look.Formatting;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Running text read in pieces is put together the way a reader reads it, where the pieces meet.
 */
class InlinesTest {

    private static final Characters FIRST = new Characters("a");

    private static final Characters SECOND = new Characters("b");

    @Test
    void joinsTwoSpacesIntoOne() {
        assertEquals(List.of(new Space()), Inlines.of(new Space()).plus(Inlines.of(new Space())).items());
    }

    @Test
    void keepsTheLineEndWhereASpaceMeetsOne() {
        assertEquals(List.of(new SoftBreak()), Inlines.of(new Space()).plus(Inlines.of(new SoftBreak())).items());
        assertEquals(List.of(new SoftBreak()), Inlines.of(new SoftBreak()).plus(Inlines.of(new Space())).items());
    }

    @Test
    void swallowsASpaceOnEitherSideOfALineBreak() {
        assertEquals(List.of(new LineBreak()), Inlines.of(new Space()).plus(Inlines.of(new LineBreak())).items());
        assertEquals(List.of(new LineBreak()), Inlines.of(new LineBreak()).plus(Inlines.of(new SoftBreak())).items());
    }

    @Test
    void keepsTwoLineBreaksApart() {
        assertEquals(
            List.of(new LineBreak(), new LineBreak()),
            Inlines.of(new LineBreak()).plus(Inlines.of(new LineBreak())).items()
        );
    }

    @Test
    void joinsCharactersThatMeet() {
        Inlines joined = new Inlines(List.of(FIRST, new Space(), SECOND))
            .plus(Inlines.of(new Characters("c")));
        assertEquals(List.of(FIRST, new Space(), new Characters("bc")), joined.items());
    }

    @Test
    void joinsTwoStretchesOfTheSameFormattingWithTheirTexts() {
        Inlines left = Inlines.of(new Formatted(Formatting.EMPHASIS, Inlines.of(FIRST)));
        Inlines right = Inlines.of(new Formatted(Formatting.EMPHASIS, Inlines.of(SECOND)));
        assertEquals(
            List.of(new Formatted(Formatting.EMPHASIS, Inlines.of(new Characters("ab")))), left.plus(right).items()
        );
    }

    @Test
    void keepsStretchesOfDifferentFormattingApart() {
        Inlines left = Inlines.of(new Formatted(Formatting.EMPHASIS, Inlines.of(FIRST)));
        Inlines right = Inlines.of(new Formatted(Formatting.STRONG, Inlines.of(SECOND)));
        assertEquals(2, left.plus(right).items().size());
    }

    @Test
    void keepsCodeThatMeetsCodeApart() {
        assertEquals(2, Inlines.of(new Code("a")).plus(Inlines.of(new Code("b"))).items().size());
    }

    @Test
    void givesEitherSideWhereTheOtherHoldsNothing() {
        Inlines text = Inlines.of(FIRST);
        assertEquals(text, text.plus(Inlines.empty()));
        assertEquals(text, Inlines.empty().plus(text));
    }

    @Test
    void trimsSpacesAndLineEndsButNotLineBreaksFromBothEnds() {
        Inlines trimmed = new Inlines(
            List.of(new SoftBreak(), new Space(), FIRST, new LineBreak(), new Space())
        ).trimmed();
        assertEquals(List.of(FIRST, new LineBreak()), trimmed.items());
    }

    @Test
    void readsAsThePlainTextOfItsPieces() {
        Inlines text = new Inlines(
            List.of(
                FIRST, new SoftBreak(), new Code("b"), new LineBreak(),
                new Quote(QuoteMark.DOUBLE, Inlines.of(new Characters("c"))), new Footnote(List.of()), new IndexTerm()
            )
        );
        assertEquals("a b " + QuoteMark.DOUBLE.opening() + "c" + QuoteMark.DOUBLE.closing(), text.text());
        assertTrue(Inlines.empty().isEmpty());
    }
}
