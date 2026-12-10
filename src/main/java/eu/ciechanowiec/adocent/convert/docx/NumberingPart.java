package eu.ciechanowiec.adocent.convert.docx;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * The numbering definitions of a converted document.
 *
 * <p>Every document carries one list without a visible marker, number one thousand, whose nine
 * levels indent by half an inch each and hang by a quarter. A paragraph continuing a list item is
 * numbered by it, so its text lines up with the item without a marker of its own. The numbering
 * definitions of the reference document are not carried.
 */
@UtilityClass
final class NumberingPart {

    /**
     * The number of the list without a visible marker.
     */
    static final int UNMARKED = 1000;

    private static final int DEFINITION = 990;

    private static final int LEVELS = 9;

    private static final int INDENT = 720;

    private static final int HANGING = 360;

    /**
     * Writes the numbering part.
     *
     * @return its markup
     */
    static String markup() {
        String levels = IntStream.range(0, LEVELS).mapToObj(NumberingPart::level).collect(Collectors.joining());
        return WordNamespaces.DECLARATION + "<w:numbering xmlns:w=\"" + WordNamespaces.MAIN + "\""
            + " xmlns:w14=\"http://schemas.microsoft.com/office/word/2010/wordml\">"
            + "<w:abstractNum w:abstractNumId=\"%d\"><w:nsid w:val=\"0000A%d\" />".formatted(DEFINITION, DEFINITION)
            + "<w:multiLevelType w:val=\"multilevel\" />" + levels + "</w:abstractNum>"
            + "<w:num w:numId=\"%d\"><w:abstractNumId w:val=\"%d\" /></w:num>".formatted(UNMARKED, DEFINITION)
            + "</w:numbering>";
    }

    private static String level(int level) {
        return ("<w:lvl w:ilvl=\"%d\"><w:numFmt w:val=\"bullet\" /><w:lvlText w:val=\" \" /><w:lvlJc w:val=\"left\" />"
            + "<w:pPr><w:ind w:left=\"%d\" w:hanging=\"%d\" /></w:pPr></w:lvl>")
            .formatted(level, INDENT * (level + 1), HANGING);
    }
}
