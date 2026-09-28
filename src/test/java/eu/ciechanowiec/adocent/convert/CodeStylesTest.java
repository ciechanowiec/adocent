package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Font inheritance and unsupported layouts at the boundary of deterministic code fitting.
 */
class CodeStylesTest {

    private static final String CONSOLAS = "<w:rFonts w:ascii=\"Consolas\" />";

    private static final String COURIER = "<w:rFonts w:ascii=\"Courier New\" />";

    private static final String SIZE = "<w:sz w:val=\"22\" />";

    private static final String RUN = "<w:r><w:rPr>%s</w:rPr><w:t>text</w:t></w:r>";

    private static final int ELEVEN_POINTS = 22;

    private static final int NINE_POINTS = 18;

    private static final int CONSOLAS_ADVANCE = 560;

    private static final int COURIER_ADVANCE = 610;

    @Test
    void readsInheritedParagraphFontsAndDocumentDefaultSizes() {
        CodeStyles styles = new CodeStyles(
            "<w:styles><w:docDefaults><w:rPrDefault><w:rPr>" + SIZE + "</w:rPr></w:rPrDefault></w:docDefaults>"
                + style("SourceCode", "<w:basedOn w:val=\"Base\" />") + style("Base", CONSOLAS) + "</w:styles>"
        );
        assertEquals(
            Optional.of(new CodeStyles.Font("Consolas", ELEVEN_POINTS, CONSOLAS_ADVANCE)), styles.font(
                RUN.formatted("")
            )
        );
    }

    @Test
    void givesCharacterStyleAndDirectFormattingTheirPrecedence() {
        CodeStyles styles = new CodeStyles(
            style("SourceCode", COURIER + "<w:sz w:val=\"30\" />")
                + style("VerbatimChar", CONSOLAS + SIZE)
        );
        String character = "<w:rStyle w:val=\"VerbatimChar\" />";
        assertEquals(
            Optional.of(new CodeStyles.Font("Consolas", ELEVEN_POINTS, CONSOLAS_ADVANCE)), styles.font(
                RUN.formatted(character)
            )
        );
        assertEquals(
            Optional.of(new CodeStyles.Font("Courier New", NINE_POINTS, COURIER_ADVANCE)),
            styles.font(RUN.formatted(character + COURIER + "<w:sz w:val=\"18\" />"))
        );
    }

    @Test
    void leavesMixedFontSizesAndFacesUnmeasured() {
        CodeStyles styles = new CodeStyles(style("SourceCode", COURIER + SIZE));
        String normal = RUN.formatted("");
        assertTrue(styles.font(normal + RUN.formatted("<w:sz w:val=\"20\" />")).isEmpty());
        assertTrue(styles.font(normal + RUN.formatted("<w:rFonts w:ascii=\"Liberation Mono\" />")).isEmpty());
        assertTrue(styles.font(normal + RUN.formatted(CONSOLAS)).isEmpty());
    }

    @Test
    void leavesUnsupportedOrMissingFontsAndSizesUnmeasured() {
        List<String> declarations = List.of(
            CONSOLAS, SIZE, CONSOLAS + "<w:sz w:val=\"0\" />", "<w:rFonts w:ascii=\"Arial\" />" + SIZE
        );
        assertTrue(
            declarations.stream().allMatch(
                properties -> new CodeStyles(style("SourceCode", properties)).font(RUN.formatted("")).isEmpty()
            )
        );
    }

    @Test
    void terminatesCyclicStyleInheritanceAndIgnoresRunsWithoutText() {
        CodeStyles styles = new CodeStyles(
            style("SourceCode", "<w:basedOn w:val=\"Parent\" />")
                + style("Parent", "<w:basedOn w:val=\"SourceCode\" />")
        );
        assertTrue(styles.font(RUN.formatted("")).isEmpty());
        assertTrue(styles.font("<w:r><w:br /></w:r>").isEmpty());
    }

    @Test
    void readsBothSupportedCourierFaces() {
        List<String> faces = List.of("Courier New", "Liberation Mono");
        assertEquals(
            List.of(COURIER_ADVANCE, COURIER_ADVANCE), faces.stream().map(
                face -> new CodeStyles(style("SourceCode", "<w:rFonts w:ascii=\"" + face + "\" />" + SIZE))
                    .font(RUN.formatted("")).orElseThrow().advance()
            ).toList()
        );
    }

    private static String style(String name, String content) {
        return "<w:style w:styleId=\"" + name + "\">" + content + "</w:style>";
    }
}
