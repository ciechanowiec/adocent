package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Decoder failures and deliberate coverage boundaries without external resources or renderer repair.
 */
class DrawioDecodingTest {

    private static final int EXCESSIVE_DEPTH = 65;

    @ParameterizedTest
    @ValueSource(strings = {"!", "YWJj", "", "AAAA"})
    void reportsMalformedCompressedPagesAtTheirPageId(String data) {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(DrawioExamples.page(data));
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
        assertEquals(Optional.of("page-one"), result.issues().getFirst().page());
    }

    @ParameterizedTest
    @ValueSource(strings = {"%", "%GG", "%C3%28", "%FF"})
    void refusesInvalidUriEscapesAndUtf8WithoutSubstitutingCharacters(String encoded) {
        assertThrows(DrawioMalformedException.class, () -> new DrawioText(new DrawioBudget()).uri(encoded));
    }

    @Test
    void decodesACompressedModelWhoseCellIdentifierContainsAPlusSign() {
        String model = DrawioExamples.model("<mxCell id=\"a+b\" parent=\"1\"/>");
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(
            DrawioExamples.page(DrawioExamples.encoded(model))
        );
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void preservesLiteralPlusSignsInIdentityAndDecodesPolishCharacters() {
        assertEquals("a+b ż", new DrawioText(new DrawioBudget()).uri("a+b%20%C5%BC"));
    }

    @Test
    void refusesTrailingCompressedBytes() {
        byte[] compressed = DrawioExamples.compressed("%3CmxGraphModel/%3E".getBytes(StandardCharsets.UTF_8));
        byte[] trailing = Arrays.copyOf(compressed, compressed.length + 1);
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(
            DrawioExamples.page(Base64.getEncoder().encodeToString(trailing))
        );
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<!DOCTYPE mxGraphModel [<!ENTITY hidden SYSTEM 'file:///never-read'>]>"
                + "<mxGraphModel>&hidden;</mxGraphModel>",
            "<!DOCTYPE mxGraphModel SYSTEM 'https://example.invalid/source'><mxGraphModel/>"
        }
    )
    void refusesDocumentTypesAsIncompleteAssessments(String xml) {
        assertThrows(FailedRunException.class, () -> new DrawioModels(new DrawioBudget()).assessed(xml));
    }

    @Test
    void refusesXmlDepthBeforeBuildingTheTree() {
        String xml = "<nested>".repeat(EXCESSIVE_DEPTH) + "</nested>".repeat(EXCESSIVE_DEPTH);
        assertThrows(FailedRunException.class, () -> new DrawioModels(new DrawioBudget()).assessed(xml));
    }

    @Test
    void refusesExcessiveExpansion() {
        byte[] text = new byte[DrawioBudget.TEXT_BYTES + 1];
        byte[] compressed = DrawioExamples.compressed(text);
        assertThrows(FailedRunException.class, () -> new DrawioText(new DrawioBudget()).inflate(compressed, true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<foreign/>", "<mxfile/>", "<mxGraphModel><root><foreign/></root></mxGraphModel>"})
    void retainsUnsupportedSourceAsUnassessed(String xml) {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(xml);
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void refusesConflictingWrapperIdsWithoutInventingDuplicateCells() {
        DrawioAssessment result = DrawioExamples.assessed("<object id=\"a\"><mxCell id=\"b\"/></object>");
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @Test
    void normalizesAnIdenticalWrapperAndCellIdOnlyOnce() {
        DrawioAssessment result = DrawioExamples.assessed("<object id=\"a\"><mxCell id=\"a\" parent=\"1\"/></object>");
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void stopsDependentChecksAfterDuplicateIdentities() {
        DrawioAssessment result = DrawioExamples.assessed(
            "<mxCell id=\"a\" parent=\"absent\"/><mxCell id=\"a\" parent=\"a\"/>"
        );
        assertEquals(List.of("DrawioDuplicateId"), result.issues().stream().map(DrawioIssue::rule).toList());
    }
}
