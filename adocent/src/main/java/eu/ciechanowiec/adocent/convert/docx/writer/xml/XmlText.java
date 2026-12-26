package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import lombok.experimental.UtilityClass;

/**
 * Text written into the markup of a part, escaped the way every part of the archive escapes it.
 *
 * <p>The same five characters are escaped in element text and in attribute values alike, the
 * apostrophe among them as a numeric reference, because that is how the parts the corrections read
 * were always written.
 */
@UtilityClass
public final class XmlText {

    /**
     * Escapes text for markup.
     *
     * @param text the text to escape
     * @return the text as markup carries it
     */
    public static String escaped(CharSequence text) {
        StringBuilder escaped = new StringBuilder(text.length());
        text.codePoints().forEach(character -> escaped.append(reference(character)));
        return escaped.toString();
    }

    private static String reference(int character) {
        return switch (character) {
            case '&' -> "&amp;";
            case '<' -> "&lt;";
            case '>' -> "&gt;";
            case '"' -> "&quot;";
            case '\'' -> "&#39;";
            default -> Character.toString(character);
        };
    }
}
