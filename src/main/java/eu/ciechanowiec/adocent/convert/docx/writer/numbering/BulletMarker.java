package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import java.util.List;
import java.util.Optional;

/**
 * The marker of a list whose items are bulleted.
 *
 * <p>Every bulleted list is marked alike, whatever mark the source asks for: a filled dot, a hollow
 * circle and a filled square, each a glyph of a symbol font, taking turns from the outermost level
 * in. A bulleted list counts nothing, so its numbering starts nowhere.
 */
public record BulletMarker() implements ListMarker {

    private static final String DOT = String.valueOf((char) 0xF0B7);

    private static final String SQUARE = String.valueOf((char) 0xF0A7);

    private static final List<Glyph> GLYPHS = List.of(
        new Glyph(DOT, "Symbol"), new Glyph("o", "Courier New"), new Glyph(SQUARE, "Wingdings")
    );

    @Override
    public String identity() {
        return "991";
    }

    @Override
    public String definition(String name) {
        return NumberingDefinition.markup(name, BulletMarker::level);
    }

    @Override
    public String instance(int number, String name) {
        return "<w:num w:numId=\"%d\"><w:abstractNumId w:val=\"%s\" /></w:num>".formatted(number, name);
    }

    private static MarkerLevel level(int level) {
        Glyph glyph = GLYPHS.get(level % GLYPHS.size());
        return new MarkerLevel(level, Optional.empty(), "bullet", glyph.text(), Optional.of(glyph.font()));
    }

    /*
     * One bullet: the character it is and the font that character is a glyph of.
     */
    private record Glyph(String text, String font) {
    }
}
