package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The properties of a run are written ordered by name, inner ones first among those of one name.
 */
class RunLookTest {

    @Test
    void writesNoPropertiesForPlainText() {
        assertEquals("", RunLook.plain().markup());
    }

    @Test
    void ordersThePropertiesOfNestedFormattingByName() {
        RunLook look = RunLook.plain().with(Formatting.EMPHASIS.properties()).with(Formatting.STRONG.properties());
        assertEquals("<w:rPr><w:b /><w:bCs /><w:i /><w:iCs /></w:rPr>", look.markup());
    }

    @Test
    void writesTheInnerOfTwoPropertiesOfOneNameFirst() {
        RunLook look = RunLook.plain().with(Formatting.SUBSCRIPT.properties())
            .with(Formatting.SUPERSCRIPT.properties());
        assertEquals(
            "<w:rPr><w:vertAlign w:val=\"superscript\" /><w:vertAlign w:val=\"subscript\" /></w:rPr>", look.markup()
        );
    }

    @Test
    void writesTheInnermostCharacterStyleBeforeTheProperties() {
        RunLook look = RunLook.plain().styled(Link.STYLE).with(Formatting.STRONG.properties()).styled(Code.STYLE);
        assertEquals("<w:rPr><w:rStyle w:val=\"VerbatimChar\" /><w:b /><w:bCs /></w:rPr>", look.markup());
    }
}
