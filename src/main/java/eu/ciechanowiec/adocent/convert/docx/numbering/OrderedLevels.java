package eu.ciechanowiec.adocent.convert.docx.numbering;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * The seven-level ordered-list definition every ordered list of a converted DOCX is numbered by.
 *
 * <p>The converter writes each nesting depth of an ordered list as a definition of its own, so a word
 * processor treats the depths as unrelated lists and picks a scheme of its own for a level an author
 * adds by hand. One multilevel definition carrying the same schemes the HTML and the PDF render with
 * keeps the three renderings of a document saying the same thing.
 *
 * <p>Every marker begins at the text column of the level above it, and the gutter between a marker
 * and its text widens where the scheme writes wide markers, because a marker wider than its gutter
 * pushes its own text to the next stop and breaks the column the level reads down.
 *
 * <p>There is no Greek scheme among the ones the format names, so that one level is written twice
 * over: once as the custom scheme a recent word processor reads, and once as letters for a reader
 * that does not. The namespaces that markup needs are declared by {@link CompatNamespaces}.
 */
@UtilityClass
final class OrderedLevels {

    /**
     * The identifier the definition is given, high enough not to meet one the converter wrote.
     */
    static final String ABSTRACT_ID = "9992";

    /**
     * The distinctive identity of the definition, which is how a second run recognizes its own work.
     */
    static final String NSID = "170cd2e0";

    /**
     * The Korean level's zero-based index in Word's numbering definitions.
     */
    static final int KOREAN_LEVEL = 4;

    private static final String ROMAN = "<w:numFmt w:val=\"lowerRoman\" />";

    private static final String GREEK
        = "<mc:AlternateContent><mc:Choice Requires=\"w14\">"
            + "<w:numFmt w:val=\"custom\" w:format=\"α, β, γ, ...\" /></mc:Choice>"
            + "<mc:Fallback><w:numFmt w:val=\"lowerLetter\" /></mc:Fallback></mc:AlternateContent>";

    private static final List<String> FORMATS = List.of(
        "<w:numFmt w:val=\"upperLetter\" />", "<w:numFmt w:val=\"upperRoman\" />", GREEK,
        ROMAN, "<w:numFmt w:val=\"chosung\" />", "<w:numFmt w:val=\"hebrew1\" />",
        "<w:numFmt w:val=\"ideographDigital\" />"
    );

    private static final List<Integer> GUTTERS = List.of(540, 900, 360, 900, 900, 900, 900);

    private static final List<Integer> TEXT_LEFT = ladder();

    private static final String OPENING = "<w:abstractNum w:abstractNumId=\"" + ABSTRACT_ID
        + "\"><w:nsid w:val=\"" + NSID + "\" /><w:multiLevelType w:val=\"multilevel\" />"
        + "<w:tmpl w:val=\"00000002\" />";

    private static final String ABSTRACT_NUM = written();

    /**
     * Gives the column the text of each level begins at, which is also where the marker of the level
     * below it begins.
     *
     * @return the column of each level, deepening
     */
    static List<Integer> textLeft() {
        return TEXT_LEFT;
    }

    /**
     * Gives the definition itself, as the markup to write into the numbering part.
     *
     * @return the definition
     */
    static String definition() {
        return ABSTRACT_NUM;
    }

    /**
     * Writes a Korean item with its exact exported label instead of a native counter placeholder.
     *
     * @param label the Korean symbols identifying the item
     * @return the complete level override, including its marker and text columns
     */
    static String koreanLevel(String label) {
        return level(KOREAN_LEVEL).replace("%" + (KOREAN_LEVEL + 1) + ".", label + ".");
    }

    private static List<Integer> ladder() {
        List<Integer> columns = new ArrayList<>(GUTTERS.size());
        int marker = 0;
        for (int gutter : GUTTERS) {
            marker += gutter;
            columns.add(marker);
        }
        return List.copyOf(columns);
    }

    private static String written() {
        return IntStream.range(0, FORMATS.size())
            .mapToObj(OrderedLevels::level)
            .collect(Collectors.joining("", OPENING, "</w:abstractNum>"));
    }

    private static String level(int level) {
        int left = TEXT_LEFT.get(level);
        return "<w:lvl w:ilvl=\"" + level + "\"><w:start w:val=\"1\" />" + FORMATS.get(level)
            + "<w:suff w:val=\"tab\" /><w:lvlText w:val=\"%" + (level + 1) + ".\" />"
            + "<w:lvlJc w:val=\"left\" /><w:pPr><w:tabs><w:tab w:val=\"num\" w:pos=\"" + left
            + "\" /></w:tabs><w:ind w:left=\"" + left + "\" w:hanging=\"" + GUTTERS.get(level)
            + "\" /></w:pPr></w:lvl>";
    }
}
