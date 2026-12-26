package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/*
 * How blocks fill pages: a block that flows runs on to the next page, while a picture, a heading and
 * a framed block that fits on one page move there whole rather than end a page.
 */
class PageFlowTest {

    private static final double PRECISION = 1.0e-9;

    private static final double NEARLY_FULL = 700;

    private static final double SHORT = 100;

    @Test
    void setsAPictureOnTheNextPageWhenItDoesNotFitOnTheRestOfThisOne() {
        PageFlow flow = new PageFlow();
        flow.flowing(NEARLY_FULL);
        flow.kept(SHORT);
        assertEquals(1 + SHORT / PageFlow.PAGE, flow.pages(), PRECISION);
        PageFlow flowing = new PageFlow();
        flowing.flowing(NEARLY_FULL);
        flowing.flowing(SHORT);
        assertEquals((NEARLY_FULL + SHORT) / PageFlow.PAGE, flowing.pages(), PRECISION);
    }

    @Test
    void movesAHeadingThatWouldEndAPageToTheNextOne() {
        PageFlow flow = new PageFlow();
        flow.flowing(PageFlow.PAGE - 50);
        flow.headed(40);
        assertEquals(1 + 40 / PageFlow.PAGE, flow.pages(), PRECISION);
    }

    /*
     * A framed block that runs on to the next page moves there whole when it fits on one page, while
     * one taller than a page, or one that already starts at the head of a page, stays where it is.
     */
    @Test
    void keepsAFramedBlockTogetherWhenItFitsOnOnePage() {
        assertEquals(1 + SHORT / PageFlow.PAGE, keptAfter(NEARLY_FULL, SHORT), PRECISION);
        assertEquals((NEARLY_FULL + 800) / PageFlow.PAGE, keptAfter(NEARLY_FULL, 800), PRECISION);
        assertEquals(SHORT / PageFlow.PAGE, keptAfter(0, SHORT), PRECISION);
        assertEquals((NEARLY_FULL + 40) / PageFlow.PAGE, keptAfter(NEARLY_FULL, 40), PRECISION);
    }

    private static double keptAfter(double before, double block) {
        PageFlow flow = new PageFlow();
        flow.flowing(before);
        PageMark mark = flow.mark();
        flow.flowing(block);
        flow.keptSince(mark);
        return flow.pages();
    }
}
