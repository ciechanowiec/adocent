package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An SVG image is read for the draw.io source its root carries, and an image carrying none is passed
 * over whatever document type it names by its identifiers alone.
 */
class DrawioSvgTest {

    private static final String SVG = "svg";

    private static final Path CARRYING = Path.of("src/test/resources/sources/drawio-valid-negative-position.en.svg");

    @Test
    @SneakyThrows
    void readsTheSourceOfAnSvgNamingNoDocumentType() {
        DrawioAssessment result = new DrawioAsset(SVG, new DrawioBudget()).assessed(Files.readAllBytes(CARRYING));
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void leavesAnSvgRootWrittenWithAPrefixUnassessed() {
        String svg = "<s:svg xmlns:s=\"http://www.w3.org/2000/svg\" content=\"%3CmxGraphModel%2F%3E\"/>";
        DrawioAssessment result = new DrawioAsset(SVG, new DrawioBudget()).assessed(
            svg.getBytes(StandardCharsets.UTF_8)
        );
        assertFalse(result.supported());
    }

    /*
     * Drawing programs name the SVG document type by its identifiers, which the reader neither reads
     * nor fetches, so an image carrying no source is passed over whatever document type it names
     * that way. The installed baseline stopped the whole run on every one of them.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "<!DOCTYPE svg PUBLIC \"-//W3C//DTD SVG 1.1//EN\" \"http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd\">",
            "<?xml version=\"1.0\" standalone=\"no\"?>\n<!DOCTYPE svg SYSTEM \"svg11.dtd\">\n<!-- Drawn -->\n",
            "<!DOCTYPE svg>"
        }
    )
    void leavesAnOrdinarySvgNamingAnExternalDocumentTypeUnassessed(String prolog) {
        String svg = prolog + "<svg xmlns=\"http://www.w3.org/2000/svg\"><title>R&amp;D</title><rect/></svg>";
        DrawioAssessment result = new DrawioAsset(SVG, new DrawioBudget()).assessed(
            svg.getBytes(StandardCharsets.UTF_8)
        );
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    /*
     * A document type declaring anything of its own can declare entities, an entity no document type
     * declares cannot be read, and an image carrying source is read only without a document type.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "<!DOCTYPE svg [<!ENTITY ns 'x'>]><svg>&ns;</svg>", "<!DOCTYPE svg PUBLIC \"a\" \"b\" [ ]><svg/>",
            "<!DOCTYPE svg PUBLIC \"a\" \"b\"><svg>&nbsp;</svg>", "<svg>&nbsp;</svg>",
            "<!DOCTYPE svg PUBLIC \"a\" \"b\"><svg content=\"&lt;mxGraphModel/&gt;\"/>",
            "<!DOCTYPE svg SYSTEM \"svg11.dtd\"><svg content=\"%3CmxGraphModel%2F%3E\"/>"
        }
    )
    void refusesDocumentTypesThatDeclareEntitiesOrStandInImagesCarryingSource(String svg) {
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset(SVG, new DrawioBudget())
                .assessed(svg.getBytes(StandardCharsets.UTF_8))
        );
    }
}
