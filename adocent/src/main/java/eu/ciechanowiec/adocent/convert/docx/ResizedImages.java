package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.PageArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.Iterator;
import java.util.function.Function;
import java.util.regex.MatchResult;

/**
 * Every drawing of a converted DOCX, capped at the room the paragraph holding it has.
 *
 * <p>The converter carries the size of a picture over from the picture itself, so a picture wider
 * than the page runs off it. Capping the width at what the paragraph has left, and taking the height
 * down by the same proportion, ends a picture flush with the prose around it however deep in a list
 * it sits. A picture narrower than that is left the size it is.
 *
 * @param levels where every numbering of the document lays its items out
 */
record ResizedImages(NumberingLevels levels) implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite(WordTable.paragraphs().pattern());

    private static final XmlRewrite EXTENT = new XmlRewrite(
        "<wp:extent\\s+cx=\"(\\d+)\"\\s+cy=\"(\\d+)\"\\s*/>"
    );

    private static final XmlRewrite EXTENSION = new XmlRewrite(
        "<a:ext\\s+cx=\"(\\d+)\"\\s+cy=\"(\\d+)\"\\s*/>"
    );

    private static final String DRAWING = "<w:drawing";

    @Override
    public String applied(String xml) {
        if (!xml.contains(DRAWING)) {
            return xml;
        }
        Iterator<CodeBlockArea> areas = CodeBlockArea.in(xml).iterator();
        return PARAGRAPHS.in(xml, paragraph -> this.capped(paragraph.group(), areas.next().width()));
    }

    private String capped(String paragraph, int width) {
        int budget = width - this.levels().indentOf(paragraph);
        if (!paragraph.contains(DRAWING) || budget <= 0) {
            return paragraph;
        }
        int room = PageArea.drawn(budget);
        return EXTENSION.in(
            EXTENT.in(paragraph, scaled(room, "wp:extent")), scaled(room, "a:ext")
        );
    }

    private static Function<MatchResult, String> scaled(int room, String tag) {
        return drawing -> {
            int width = Integer.parseInt(drawing.group(1));
            int height = Integer.parseInt(drawing.group(2));
            return width <= room
                ? drawing.group()
                : "<" + tag + " cx=\"" + room + "\" cy=\"" + (long) height * room / width + "\" />";
        };
    }
}
