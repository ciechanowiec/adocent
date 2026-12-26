package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.note.CompactFootnotes;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What the style corrections do to the style sheets the reference document does not carry.
 *
 * <p>The reference document defines every style the corrections touch and defines each of them the
 * same way every time, so the corpus meets one shape of a style and no other. A reference document a
 * person supplies need not: it may leave the source code style out, align it already, define it with
 * no paragraph properties at all, or space a heading with no gap above it to mirror below.
 */
class StylePartTest {

    private static final String SOURCE = "<w:style w:type=\"paragraph\" w:styleId=\"SourceCode\">";

    private static final String NAME = "<w:name w:val=\"Source Code\" />";

    private static final String ALIGNED = "<w:jc w:val=\"left\" />";

    private static final String HEADING = "<w:style w:type=\"paragraph\" w:styleId=\"Heading2\">";

    private static String styled(String body) {
        return SOURCE + body + "</w:style>";
    }

    private static String heading(String properties) {
        return HEADING + "<w:pPr>" + properties + "</w:pPr></w:style>";
    }

    @Test
    void alignsNoStyleSheetThatDefinesNoSourceCodeStyle() {
        String other = heading("<w:spacing w:before=\"240\" w:after=\"240\" />");
        assertEquals(other, new LeftAlignedSourceCode().applied(other));
    }

    @Test
    void alignsNoSourceCodeStyleThatAlreadyAlignsItself() {
        String already = styled(NAME + "<w:pPr>" + ALIGNED + "</w:pPr>");
        assertEquals(already, new LeftAlignedSourceCode().applied(already));
    }

    @Test
    void alignsASourceCodeStyleBehindThePropertiesItDeclares() {
        assertEquals(
            styled(NAME + "<w:pPr><w:spacing w:after=\"0\" />" + ALIGNED + "</w:pPr>"),
            new LeftAlignedSourceCode().applied(styled(NAME + "<w:pPr><w:spacing w:after=\"0\" /></w:pPr>"))
        );
    }

    @Test
    void writesThePropertiesOfASourceCodeStyleThatDeclaresNone() {
        assertEquals(
            styled("<w:pPr>" + ALIGNED + "</w:pPr>" + NAME),
            new LeftAlignedSourceCode().applied(styled(NAME))
        );
    }

    @Test
    void closesPropertiesThatAreClosedAndLeavesPropertiesThatAreNot() {
        assertEquals(
            List.of("<w:pPr><w:spacing />", NAME),
            List.of(
                StyleProperties.closing("<w:pPr><w:spacing /></w:pPr>"),
                StyleProperties.closing(NAME)
            )
        );
    }

    @Test
    void mirrorsNeitherAHeadingThatSpacesItselfNowhereNorOneWithNoGapAbove() {
        List<String> untouched = List.of(heading("<w:keepNext />"), heading("<w:spacing w:after=\"240\" />"));
        assertEquals(
            untouched, untouched.stream().map(new SymmetricHeadingSpacing()::applied).toList()
        );
    }

    @Test
    void mirrorsTheGapAboveAHeadingOverTheOneBelowItAlreadyDeclares() {
        assertEquals(
            heading("<w:spacing w:before=\"240\" w:after=\"240\" />"),
            new SymmetricHeadingSpacing().applied(
                heading("<w:spacing w:before=\"240\" w:after=\"60\" />")
            )
        );
    }

    @Test
    void mirrorsTheGapAboveAHeadingThatDeclaresNoneBelowIt() {
        assertEquals(
            heading("<w:spacing w:before=\"240\" w:after=\"240\" />"),
            new SymmetricHeadingSpacing().applied(heading("<w:spacing w:before=\"240\" />"))
        );
    }

    @Test
    void keepsTheSizeAFootnoteStyleAlreadyReadsAt() {
        String footnote = "<w:style w:type=\"paragraph\" w:styleId=\"FootnoteText\">"
            + "<w:name w:val=\"Footnote Text\" /><w:rPr><w:sz w:val=\"18\" /></w:rPr></w:style>";
        assertEquals(
            footnote.replace(
                "</w:style>",
                "<w:pPr><w:spacing w:before=\"0\" w:after=\"0\" />"
                    + "<w:tabs><w:tab w:val=\"left\" w:pos=\"260\" /></w:tabs>"
                    + "<w:ind w:left=\"260\" w:hanging=\"260\" /></w:pPr></w:style>"
            ),
            new CompactFootnotes().applied(footnote)
        );
    }
}
