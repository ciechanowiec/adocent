package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleFonts;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The numbering part of a converted DOCX, given the definition that numbers its headings.
 *
 * <p>The converter writes the numbering part from nothing every time, so the definition cannot be
 * carried by the reference document the way the styles are: the styles bind the heading styles to a
 * definition, and this writes the definition they are bound to. With it a word processor renders the
 * headings as 1, 1.1, 1.1.1 and renumbers them as sections are written and removed.
 *
 * <p>Every section identifier begins at the column the body text begins at, whatever the depth of the
 * section, and the title hangs, so a title that wraps begins where its own first line began. The hang
 * widens with the depth and is sized for the widest identifier a document realistically writes, two
 * digits to a component, because an identifier wider than its hang pushes its title to the next stop.
 *
 * @param fonts the effective fonts of the reference document's heading styles
 */
public record HeadingNumbering(StyleFonts fonts) implements PartTransform {

    /**
     * The identifier of the numbering instance the heading styles are bound to.
     */
    public static final String NUM_ID = "9001";

    private static final String ABSTRACT_ID = "9991";

    private static final String NSID = "170cd2df";

    private static final String MARKER = "<w:nsid w:val=\"" + NSID + "\" />";

    private static final int DEPTH = 9;

    private static final int STYLED = 6;

    private static final int HANG = 720;

    private static final int WIDENING = 360;

    private static final String NUM
        = "<w:num w:numId=\"" + NUM_ID + "\"><w:abstractNumId w:val=\"" + ABSTRACT_ID + "\" /></w:num>";

    @Override
    public String applied(String xml) {
        if (xml.contains(MARKER)) {
            return xml;
        }
        int first = xml.indexOf("<w:abstractNum ");
        String definition = this.written();
        return first < 0
            ? NumberingPart.opening(xml, definition + NUM)
            : XmlRewrite.once(
                xml.substring(0, first) + definition + xml.substring(first),
                "</w:numbering>", NUM + "</w:numbering>"
            );
    }

    private String written() {
        return "<w:abstractNum w:abstractNumId=\"" + ABSTRACT_ID + "\"><w:nsid w:val=\"" + NSID
            + "\" /><w:multiLevelType w:val=\"multilevel\" /><w:tmpl w:val=\"00000001\" />"
            + IntStream.range(0, DEPTH).mapToObj(this::level).collect(Collectors.joining())
            + "</w:abstractNum>";
    }

    private String level(int level) {
        int hang = HANG + WIDENING * level;
        String font = level < STYLED ? this.fonts().of("Heading%d".formatted(level + 1)) : "";
        String properties = font.isEmpty() ? "" : "<w:rPr>" + font + "</w:rPr>";
        return "<w:lvl w:ilvl=\"" + level + "\"><w:start w:val=\"1\" /><w:numFmt w:val=\"decimal\" />"
            + style(level) + "<w:suff w:val=\"tab\" /><w:lvlText w:val=\"" + text(level)
            + "\" /><w:lvlJc w:val=\"left\" /><w:pPr><w:ind w:left=\"" + hang + "\" w:hanging=\"" + hang
            + "\" /></w:pPr>" + properties + "</w:lvl>";
    }

    /*
     * Only the depths a document writes headings at are bound to a heading style. The deeper levels
     * exist so that a list numbered by this definition never runs out of levels.
     */
    private static String style(int level) {
        return level < STYLED ? "<w:pStyle w:val=\"Heading%d\" />".formatted(level + 1) : "";
    }

    private static String text(int level) {
        return IntStream.rangeClosed(1, level + 1)
            .mapToObj(component -> "%" + component)
            .collect(Collectors.joining(".", "", "."));
    }
}
