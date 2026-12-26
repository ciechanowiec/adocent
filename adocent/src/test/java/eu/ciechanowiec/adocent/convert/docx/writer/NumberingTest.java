package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The numbering part defines each marker of a list once and numbers every list on its own.
 */
class NumberingTest {

    private static final String DOT = String.valueOf((char) 0xF0B7);

    private static final String SQUARE = String.valueOf((char) 0xF0A7);

    private static final Pattern DEFINITION = Pattern.compile(
        "<w:abstractNum w:abstractNumId=\"([^\"]+)\"><w:nsid w:val=\"([^\"]+)\""
    );

    private static final Pattern INSTANCE = Pattern.compile(
        "<w:num w:numId=\"(\\d+)\"><w:abstractNumId w:val=\"([^\"]+)\""
    );

    @Test
    void definesEachMarkerOnceInTheOrderOfItsFirstList(@TempDir Path root) {
        String numbering = numbering(
            root, list("orderedlist numeration=\"loweralpha\"") + list("itemizedlist") + list("orderedlist")
                + list("orderedlist numeration=\"loweralpha\"") + list("itemizedlist mark=\"square\"")
        );
        assertEquals(
            List.of("990 0000A990", "99701 00A99701", "991 0000A991", "99401 00A99401"), definitions(numbering)
        );
        assertEquals(
            List.of("1000 990", "1001 99701", "1002 991", "1003 99401", "1004 99701", "1005 991"), instances(numbering)
        );
    }

    @Test
    void namesTheDefinitionOfANumberedListByItsNumerationAndStart(@TempDir Path root) {
        String numbering = numbering(
            root, list("orderedlist numeration=\"lowerroman\"") + list("orderedlist numeration=\"upperroman\"")
                + list("orderedlist numeration=\"upperalpha\" startingnumber=\"3\"")
                + list("orderedlist numeration=\"qanda\" startingnumber=\"0\"")
                + list("orderedlist startingnumber=\"x\"")
                + list("orderedlist startingnumber=\"999\"")
        );
        assertEquals(
            List.of(
                "990 0000A990", "99501 00A99501", "99601 00A99601", "99803 00A99803", "99400 00A99400",
                "99401 00A99401", "9940999 A9940999"
            ),
            definitions(numbering)
        );
    }

    @Test
    void countsOnlyTheDefinitionsWithoutAValidNameTowardsTheNumbersOfTheirOwn(@TempDir Path root) {
        String numbering = numbering(
            root, list("orderedlist startingnumber=\"5\"") + list("orderedlist startingnumber=\"-2\"")
        );
        assertEquals(List.of("1000 990", "1001 99405", "1002 981"), instances(numbering));
    }

    @Test
    void identifiesTheDefinitionOfAListStartingOutsideWhatItsNameHoldsByAValidNumberOfItsOwn(@TempDir Path root) {
        String numbering = numbering(
            root, list("orderedlist startingnumber=\"1000\"") + list("orderedlist startingnumber=\"-2\"")
                + list("orderedlist numeration=\"loweralpha\" startingnumber=\"123456\"")
                + list("orderedlist startingnumber=\"-2\"")
        );
        assertEquals(
            List.of("990 0000A990", "981 0000A981", "982 0000A982", "983 0000A983"), definitions(numbering)
        );
        assertEquals(List.of("1000 990", "1001 981", "1002 982", "1003 983", "1004 982"), instances(numbering));
        assertTrue(numbering.contains("<w:lvl w:ilvl=\"0\"><w:start w:val=\"-2\" />"), numbering);
        assertTrue(
            numbering.contains(
                "<w:num w:numId=\"1003\"><w:abstractNumId w:val=\"983\" /><w:lvlOverride w:ilvl=\"0\">"
                    + "<w:startOverride w:val=\"123456\" />"
            ),
            numbering
        );
    }

    @Test
    void countsEveryLevelOfANumberedListFromItsStartInItsNumeration(@TempDir Path root) {
        String numbering = numbering(root, list("orderedlist numeration=\"upperalpha\" startingnumber=\"3\""));
        assertTrue(
            numbering.contains(
                "<w:lvl w:ilvl=\"1\"><w:start w:val=\"3\" /><w:numFmt w:val=\"upperLetter\" />"
                    + "<w:lvlText w:val=\"%2.\" />"
                    + "<w:lvlJc w:val=\"left\" /><w:pPr><w:ind w:left=\"1440\" w:hanging=\"360\" /></w:pPr></w:lvl>"
            ),
            numbering
        );
        assertTrue(
            numbering.contains(
                "<w:num w:numId=\"1001\"><w:abstractNumId w:val=\"99803\" /><w:lvlOverride w:ilvl=\"0\">"
                    + "<w:startOverride w:val=\"3\" /></w:lvlOverride>"
            ),
            numbering
        );
        assertTrue(numbering.contains("<w:lvlOverride w:ilvl=\"8\"><w:startOverride w:val=\"3\" />"), numbering);
    }

    @Test
    void bulletsTheLevelsOfABulletedListWithGlyphsOfSymbolFontsInTurn(@TempDir Path root) {
        String numbering = numbering(root, list("itemizedlist"));
        assertTrue(
            numbering.contains(
                "<w:lvl w:ilvl=\"0\"><w:numFmt w:val=\"bullet\" /><w:lvlText w:val=\"" + DOT
                    + "\" /><w:lvlJc w:val=\"left\" />"
                    + "<w:pPr><w:ind w:left=\"720\" w:hanging=\"360\" /></w:pPr><w:rPr><w:rFonts w:ascii=\"Symbol\""
                    + " w:hAnsi=\"Symbol\" w:cs=\"Symbol\" w:hint=\"default\" /></w:rPr></w:lvl>"
            ),
            numbering
        );
        assertTrue(numbering.contains("<w:lvl w:ilvl=\"4\"><w:numFmt w:val=\"bullet\" /><w:lvlText w:val=\"o\" />"));
        assertTrue(numbering.contains("<w:lvlText w:val=\"" + SQUARE + "\" />"), numbering);
        assertTrue(numbering.contains("<w:num w:numId=\"1001\"><w:abstractNumId w:val=\"991\" /></w:num>"), numbering);
    }

    @Test
    void writesOnlyTheListWithoutAVisibleMarkerForADocumentWithoutLists(@TempDir Path root) {
        String numbering = numbering(root, "<simpara>a</simpara>");
        assertEquals(List.of("990 0000A990"), definitions(numbering));
        assertEquals(List.of("1000 990"), instances(numbering));
    }

    private static String list(String opening) {
        String name = opening.split(" ", -1)[0];
        return "<%s><listitem><simpara>a</simpara></listitem></%s>".formatted(opening, name);
    }

    private static String numbering(Path root, String markup) {
        return WrittenDocx.article(root, markup).text("word/numbering.xml");
    }

    private static List<String> definitions(String numbering) {
        return DEFINITION.matcher(numbering).results().map(found -> found.group(1) + " " + found.group(2)).toList();
    }

    private static List<String> instances(String numbering) {
        return INSTANCE.matcher(numbering).results().map(found -> found.group(1) + " " + found.group(2)).toList();
    }
}
