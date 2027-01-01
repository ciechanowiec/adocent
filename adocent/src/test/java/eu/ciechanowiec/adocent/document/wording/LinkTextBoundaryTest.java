package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The words a link shows end at the bracket closing the link, whatever brackets they hold and however long they are.
 */
class LinkTextBoundaryTest {

    @Test
    void readsALinkTextOfAnyLength() {
        String text = "retained ".repeat(12_000).strip();
        assertEquals(
            "Read " + text + " today.", new ReferenceNaming("Read link:guide.html[" + text + "^] today.").shown()
        );
        assertEquals(
            "Read [.abbr]#Acas# " + text + " today.",
            new ReferenceNaming("Read link:guide.html[[.abbr]#Acas# " + text + "] today.").shown()
        );
        String unclosed = "Read link:guide.html[" + text;
        assertEquals(unclosed, new ReferenceNaming(unclosed).shown());
    }

    @Test
    void closesALinkAtTheOnlyBracketLeftForIt() {
        assertEquals("Read the [guide today.", new ReferenceNaming("Read link:a.html[the [guide] today.").shown());
        assertEquals("Read the [guide today.", new ReferenceNaming("Read link:a.html[the [guide^] today.").shown());
        assertEquals("Read [a] b today.", new ReferenceNaming("Read link:a.html[[a] b^] today.").shown());
    }
}
