package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.util.Optional;

/**
 * One level of a numbering definition: how the paragraphs of a list nested that deep are marked and
 * indented.
 *
 * <p>Every level indents by half an inch more than the one outside it and hangs its marker by a
 * quarter of an inch. A level that counts starts from a number, and a level whose marker is a glyph
 * of a symbol font names that font.
 *
 * @param level  the level, from zero for a list that stands in no other
 * @param start  the number the level counts from, or nothing when it does not count
 * @param format the format of the marker, such as decimal or bullet
 * @param text   the text of the marker, in which a percent sign and a level stand for its number
 * @param font   the font the marker is set in, or nothing when it takes the font of its paragraph
 */
public record MarkerLevel(int level, Optional<Integer> start, String format, String text, Optional<String> font) {

    /**
     * How many levels every numbering definition has.
     */
    static final int LEVELS = 9;

    private static final int INDENT = 720;

    private static final int HANGING = 360;

    /**
     * Gives how far the text of the items of a level is indented.
     *
     * @param level the level, from zero for a list that stands in no other
     * @return the indentation, in twentieths of a point
     */
    public static int indent(int level) {
        return INDENT * (level + 1);
    }

    /**
     * Writes the level.
     *
     * @return its markup
     */
    String markup() {
        return "<w:lvl w:ilvl=\"%d\">".formatted(this.level())
            + this.start().map("<w:start w:val=\"%d\" />"::formatted).orElse("")
            + "<w:numFmt w:val=\"%s\" /><w:lvlText w:val=\"%s\" /><w:lvlJc w:val=\"left\" />"
                .formatted(this.format(), XmlText.escaped(this.text()))
            + "<w:pPr><w:ind w:left=\"%d\" w:hanging=\"%d\" /></w:pPr>".formatted(indent(this.level()), HANGING)
            + this.font().map(MarkerLevel::fonts).orElse("")
            + "</w:lvl>";
    }

    private static String fonts(String name) {
        return "<w:rPr><w:rFonts w:ascii=\"%1$s\" w:hAnsi=\"%1$s\" w:cs=\"%1$s\" w:hint=\"default\" /></w:rPr>"
            .formatted(name);
    }
}
