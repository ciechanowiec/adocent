package eu.ciechanowiec.adocent.convert.docx.writer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The number a footnote opens with is a mark the word processor draws rather than text of the note.
 */
class FootnoteMarkTest {

    @Test
    void addsNothingToThePlainTextOfTheNote() {
        assertEquals("note", new Inlines(List.of(new FootnoteMark(), new Characters("note"))).text());
    }
}
