package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Text is escaped for markup, the apostrophe as a numeric reference.
 */
class XmlTextTest {

    private static final String EMOJI = Character.toString(0x1F600);

    @Test
    void escapesTheFiveCharactersMarkupReserves() {
        assertEquals("a &amp; &lt;b&gt; &quot;c&quot; &#39;d&#39;", XmlText.escaped("a & <b> \"c\" 'd'"));
    }

    @Test
    void keepsEveryOtherCharacterIncludingOnesBeyondTheBasicPlane() {
        String text = "zażółć " + EMOJI;
        assertEquals(text, XmlText.escaped(text));
    }
}
