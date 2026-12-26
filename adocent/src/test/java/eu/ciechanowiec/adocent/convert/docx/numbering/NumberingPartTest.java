package eu.ciechanowiec.adocent.convert.docx.numbering;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.wordml.StyleFonts;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * What the numbering definitions and the indices read off them answer over a bare part.
 *
 * <p>The converter writes a numbering part for every document that carries a list, so the fixture
 * always meets a part with definitions already in it and never meets the readings around that: a part
 * a document without a single list converts to, a part a run has already written its own definitions
 * into, and a part the converter left unclosed. Those readings decide where a definition is written,
 * whether a second run writes it twice, and what the indices answer where they were given nothing.
 */
class NumberingPartTest {

    private static final Pattern SHAPES = Pattern.compile("<w:abstractNum w:abstractNumId=\"(\\d+)\">");

    private static final Pattern NUMBERS = Pattern.compile("<w:num w:numId=\"(\\d+)\">");

    private static final int INDENT = 720;

    private static final int DECLARED = 360;

    private static final String BARE = "<w:numbering xmlns:w=\"w\"></w:numbering>";

    private static final String LEVEL
        = "<w:lvl w:ilvl=\"0\"><w:numFmt w:val=\"decimal\" /><w:lvlText w:val=\"%1.\" />"
            + "<w:pPr><w:ind w:left=\"720\" w:hanging=\"360\" /></w:pPr></w:lvl>";

    private static final String CONVERTED
        = "<w:numbering xmlns:w=\"w\"><w:abstractNum w:abstractNumId=\"5\">" + LEVEL + "</w:abstractNum>"
            + "<w:num w:numId=\"3\"><w:abstractNumId w:val=\"5\" /></w:num></w:numbering>";

    private static final String CONTINUATION
        = "<w:numbering xmlns:w=\"w\"><w:abstractNum w:abstractNumId=\"6\">"
            + "<w:lvl w:ilvl=\"0\"><w:lvlText w:val=\" \" /></w:lvl></w:abstractNum>"
            + "<w:num w:numId=\"4\"><w:abstractNumId w:val=\"6\" /></w:num></w:numbering>";

    private static final String LISTED
        = "<w:p><w:pPr><w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"3\" /></w:numPr></w:pPr></w:p>";

    private static String written(String numbering) {
        return new UnifiedOrderedLists().applied(new HeadingNumbering(new StyleFonts("")).applied(numbering));
    }

    private static List<String> identifiers(Pattern element, String numbering) {
        return element.matcher(numbering).results().map(found -> found.group(1)).toList();
    }

    @Test
    void writesBothDefinitionsIntoAPartThatCarriesNotOneOfItsOwn() {
        assertEquals(List.of("9992", "9991"), identifiers(SHAPES, written(BARE)));
    }

    @Test
    void pointsTheDefinitionsAtTheirNumbersInAPartThatCarriesNotOneOfItsOwn() {
        assertEquals(List.of("9001"), identifiers(NUMBERS, written(BARE)));
    }

    @Test
    void writesNeitherDefinitionASecondTimeOverAPartARunAlreadyWrote() {
        assertEquals(written(CONVERTED), written(written(CONVERTED)));
    }

    @Test
    void leavesAPartClaimingTheOrderedDefinitionWithoutCarryingItAsItStands() {
        String claimed = "<w:numbering><w:nsid w:val=\"" + OrderedLevels.NSID + "\" /></w:numbering>";
        assertEquals(claimed, new UnifiedOrderedLists().applied(claimed));
    }

    @Test
    void leavesAnOrderedDefinitionThatIsNeverClosedAsItStands() {
        String unclosed = "<w:numbering><w:abstractNum w:abstractNumId=\"" + OrderedLevels.ABSTRACT_ID
            + "\"><w:nsid w:val=\"" + OrderedLevels.NSID + "\" />";
        assertEquals(unclosed, new UnifiedOrderedLists().applied(unclosed));
    }

    @Test
    void writesNoHeadingNumberIntoAPartThatNeverClosesItself() {
        String unclosed = "<w:numbering><w:abstractNum w:abstractNumId=\"5\">" + LEVEL + "</w:abstractNum>";
        assertEquals(List.of(), identifiers(NUMBERS, new HeadingNumbering(new StyleFonts("")).applied(unclosed)));
    }

    @Test
    void readsNoLevelDeeperThanTheDefinitionOfTheNumberReaches() {
        assertEquals(Optional.empty(), NumberingLevels.in(CONVERTED).at("3", 1));
    }

    @Test
    void readsTheIndentOfAParagraphOffTheDefinitionItsNumberPointsAt() {
        assertEquals(INDENT, NumberingLevels.in(CONVERTED).indentOf(LISTED));
    }

    @Test
    void readsTheIndentAParagraphDeclaresItselfAheadOfTheDefinition() {
        assertEquals(
            DECLARED,
            NumberingLevels.in(CONVERTED).indentOf(
                LISTED.replace("</w:numPr>", "</w:numPr><w:ind w:left=\"360\" />")
            )
        );
    }

    @Test
    void readsNoIndentForAParagraphThatNeitherDeclaresOneNorNamesAList() {
        assertEquals(0, NumberingLevels.in(CONVERTED).indentOf("<w:p><w:pPr></w:pPr></w:p>"));
    }

    @Test
    void readsNoListReferenceOffAParagraphNamingALevelWithoutANumber() {
        assertEquals(
            Optional.empty(),
            ListReference.in("<w:p><w:pPr><w:numPr><w:ilvl w:val=\"0\" /></w:numPr></w:pPr></w:p>")
        );
    }

    @Test
    void countsAsAContinuationOnlyTheNumberWhoseDefinitionPrintsNothing() {
        assertEquals(
            List.of(false, true),
            List.of(
                ContinuationNumbers.in(CONVERTED).carries("3"),
                ContinuationNumbers.in(CONTINUATION).carries("4")
            )
        );
    }

    @Test
    void countsAsNoContinuationANumberOrAShapeSayingNothingOfWhatItIs() {
        String shapeless = CONTINUATION.replace(
            "<w:lvl w:ilvl=\"0\"><w:lvlText w:val=\" \" /></w:lvl>", "<w:lvl w:ilvl=\"1\" />"
        );
        String nameless = CONTINUATION.replace("<w:abstractNumId w:val=\"6\" />", "");
        assertEquals(
            List.of(false, false),
            List.of(
                ContinuationNumbers.in(shapeless).carries("4"),
                ContinuationNumbers.in(nameless).carries("4")
            )
        );
    }
}
