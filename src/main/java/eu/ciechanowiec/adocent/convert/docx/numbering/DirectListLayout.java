package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * The columns of a list paragraph of a converted DOCX, written into the paragraph itself.
 *
 * <p>A word processor reads the columns of an item from the numbering it belongs to, and reads them
 * differently from one another. Writing the columns onto the paragraph leaves nothing to be read from
 * anywhere else, so every word processor lays the item out on the columns the numbering meant.
 *
 * <p>Where a property goes is not a matter of taste: a word processor reads the properties of a
 * paragraph as a strict sequence and drops one written out of turn. The indent of a paragraph follows
 * everything it may follow and precedes a fixed set of properties, so it goes directly before the
 * first of that set or, where none is present, at the end.
 */
@UtilityClass
public final class DirectListLayout {

    private static final Pattern PROPERTIES = Pattern.compile("(?U)<w:pPr\\b[^>]*>(.*?)</w:pPr>", Pattern.DOTALL);

    private static final Pattern NUMBERING = Pattern.compile("<w:numPr>(.*?)</w:numPr>", Pattern.DOTALL);

    private static final Pattern INDENT = Pattern.compile("(?U)<w:ind\\b[^/]*/>");

    private static final Pattern TABS = Pattern.compile("<w:tabs>.*?</w:tabs>", Pattern.DOTALL);

    private static final Pattern SPACING = Pattern.compile("(?U)<w:spacing\\b[^/]*/>");

    private static final Pattern LATE = Pattern.compile(
        "(?U)<w:(?:contextualSpacing|mirrorIndents|suppressOverlap|jc|textDirection|textAlignment"
            + "|textboxTightWrap|outlineLvl|divId|cnfStyle|rPr|sectPr|pPrChange)\\b"
    );

    private static final String CLOSING = "</w:pPr>";

    /**
     * Turns one paragraph of a list whose marker says nothing into a plain paragraph standing at a
     * column of its own.
     *
     * @param paragraph the paragraph to lay out
     * @param left      the column its text stands at
     * @return the paragraph, belonging to no list and standing where it is told to
     */
    public static String continued(String paragraph, int left) {
        Matcher declared = PROPERTIES.matcher(paragraph);
        if (!declared.find()) {
            return paragraph;
        }
        String properties = stripped(INDENT, dropped(declared.group()));
        Matcher late = LATE.matcher(properties);
        int at = late.find() ? late.start() : properties.lastIndexOf(CLOSING);
        return written(
            paragraph, declared,
            properties.substring(0, at) + "<w:ind w:left=\"" + left + "\" />" + properties.substring(at)
        );
    }

    /**
     * Pins the text column and the marker column of one paragraph of a list.
     *
     * @param paragraph the paragraph to lay out
     * @param left      the column its text stands at
     * @param hanging   the distance its marker stands back from there
     * @return the paragraph carrying both columns of its own
     */
    static String numbered(String paragraph, int left, int hanging) {
        Matcher declared = PROPERTIES.matcher(paragraph);
        if (!declared.find()) {
            return paragraph;
        }
        String properties = stripped(INDENT, stripped(TABS, declared.group()));
        Matcher numbering = NUMBERING.matcher(properties);
        return numbering.find()
            ? written(paragraph, declared, laid(properties, numbering.end(), left, hanging))
            : paragraph;
    }

    /*
     * The properties of one paragraph, carrying the tab stop its marker is followed by and the two
     * columns its list stands on, each written where the sequence a paragraph is read in puts it.
     */
    private static String laid(String properties, int named, int left, int hanging) {
        String tabs = "<w:tabs><w:tab w:val=\"num\" w:pos=\"" + left + "\" /></w:tabs>";
        String tabbed = properties.substring(0, named) + tabs + properties.substring(named);
        Matcher spacing = SPACING.matcher(tabbed);
        int at = spacing.find() ? spacing.end() : named + tabs.length();
        return tabbed.substring(0, at) + "<w:ind w:left=\"" + left + "\" w:hanging=\"" + hanging
            + "\" />" + tabbed.substring(at);
    }

    private static String written(String paragraph, Matcher declared, String properties) {
        return paragraph.substring(0, declared.start()) + properties + paragraph.substring(declared.end());
    }

    private static String dropped(String properties) {
        Matcher declared = NUMBERING.matcher(properties);
        return declared.find() ? XmlRewrite.once(properties, declared.group(), "") : properties;
    }

    private static String stripped(Pattern property, String properties) {
        return property.matcher(properties).replaceAll("");
    }
}
