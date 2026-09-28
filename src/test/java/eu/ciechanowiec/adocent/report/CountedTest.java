package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/*
 * A summary is read as a sentence, and a sentence reporting one error as one errors reads as a defect
 * of the tool rather than of the document.
 */
class CountedTest {

    private static final long EVERY_RULE_OF_THE_REGISTRY = 4303;

    private static final long SEVERAL = 6;

    @Test
    void writesOneOfSomethingInTheSingular() {
        assertEquals("1 error", new Counted(1, "error").written());
    }

    @Test
    void writesEveryOtherAmountInThePlural() {
        assertEquals("0 findings", new Counted(0, "finding").written());
        assertEquals("6 errors", new Counted(SEVERAL, "error").written());
        assertEquals("4,303 rules", new Counted(EVERY_RULE_OF_THE_REGISTRY, "rule").written());
    }
}
