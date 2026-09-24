package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.NativeVisual;
import eu.ciechanowiec.adocent.api.ReferenceContext;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native alt provenance, figure use and conditional title ownership remain independent facts.
 */
class NativeVisualTest {

    private static final String IMAGE = "image::gate.svg";

    private static final String DRAWING = "....\n+---+     +---+\n| A |---->| B |\n+---+     +---+\n....";

    @TempDir
    private Path root;

    @Test
    void distinguishesAuthoredAltFromAnIdenticalFilenameDefault() {
        List<NativeVisual> visuals = this.visuals(IMAGE + "[]\n\n" + IMAGE + "[gate]");
        assertEquals(2, visuals.size());
        assertEquals(Optional.empty(), visuals.getFirst().image().orElseThrow().alt());
        assertEquals(Optional.of("gate"), visuals.getLast().image().orElseThrow().alt());
        assertFalse(visuals.getFirst().origin().figure());
        assertFalse(visuals.getLast().origin().figure());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "alt=\"\"", "Map,alt=\"\"", "alt=\" \""})
    void retainsNativeEmptyNamedAndQuotedValues(String attributes) {
        NativeVisual visual = this.visuals(IMAGE + "[" + attributes + "]").getFirst();
        assertTrue(visual.image().orElseThrow().alt().orElseThrow().isBlank());
        assertFalse(visual.origin().figure());
    }

    @Test
    void readsQuotedCommasAndNativeNamedPrecedenceWithAnIndependentTitle() {
        NativeVisual visual = this.visuals(IMAGE + "[\"A, B\",alt=\"Named\",title=\"Gate\"]").getFirst();
        assertEquals(Optional.of("Named"), visual.image().orElseThrow().alt());
        assertEquals(Optional.of("Gate"), visual.caption().text());
        assertTrue(visual.caption().assessed());
    }

    @Test
    void retainsAttributeValuesAtEachNativeOccurrence() {
        List<NativeVisual> visuals = this.visuals(
            ":label: first\n\n" + IMAGE + "[alt=\"{label}\"]\n\n:label: second\n\n" + IMAGE + "[alt=\"{label}\"]"
        );
        assertEquals(
            List.of("first", "second"),
            visuals.stream().map(visual -> visual.image().orElseThrow().alt().orElseThrow()).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Map of the gate", "unrelated marker"})
    void preservesAuthoredAltBesideAnAuthorWritableDefaultMarker(String marker) {
        NativeVisual visual = this.visuals(IMAGE + "[alt=\"Map of the gate\",default-alt=\"" + marker + "\"]")
            .getFirst();
        assertEquals(Optional.of("Map of the gate"), visual.image().orElseThrow().alt());
        assertTrue(visual.image().orElseThrow().assessed());
    }

    @Test
    void keepsUnsupportedAttributeListProvenanceUnassessed() {
        NativeVisual visual = this.visuals(
            ":fields: title=\"Gate\"\n\n" + IMAGE + "[{fields},default-alt=\"marker\"]"
        ).getFirst();
        assertFalse(visual.image().orElseThrow().assessed());
        assertEquals(Optional.empty(), visual.image().orElseThrow().alt());
        NativeVisual fallback = this.visuals(IMAGE + "[]").getFirst();
        assertTrue(fallback.image().orElseThrow().assessed());
        assertEquals(Optional.empty(), fallback.image().orElseThrow().alt());
    }

    @Test
    void keepsQuotedCommasAndAttributeLikeCaptionTextDistinctUnderTheMarker() {
        List<NativeVisual> visuals = this.visuals(
            IMAGE + "[\"Map, inlet\",default-alt=\"Map, inlet\"]\n\n"
                + IMAGE + "[title=\"Caption, alt=not-a-field\",default-alt=marker]"
        );
        assertEquals(Optional.of("Map, inlet"), visuals.getFirst().image().orElseThrow().alt());
        assertTrue(visuals.getFirst().image().orElseThrow().assessed());
        assertEquals(Optional.empty(), visuals.getLast().image().orElseThrow().alt());
        assertTrue(visuals.getLast().image().orElseThrow().assessed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"The following figure shows the gate.", "Poniższy rysunek przedstawia bramę."})
    void requiresACompleteAdjacentOrdinaryFigureDeclaration(String declaration) {
        NativeVisual visual = this.visuals(declaration + "\n\n" + IMAGE + "[Map]").getFirst();
        assertTrue(visual.origin().figure());
        assertTrue(visual.image().orElseThrow().associatedProse());
        assertTrue(visual.caption().assessed());
        assertEquals(Optional.empty(), visual.caption().text());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The figure might show the gate.", "The following figure shows the gate. An unrelated sentence follows.",
            "`The following figure shows the gate.`", ":declaration: The following figure shows the gate.",
            "[quote]\n____\nThe following figure shows the gate.\n____",
            "[source,text]\n----\nThe following figure shows the gate.\n----"
        }
    )
    void declinesTokensQuotedTextAttributesAndDifferentClauses(String prefix) {
        assertFalse(this.visuals(prefix + "\n\n" + IMAGE + "[Map]").getFirst().origin().figure());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Each arrow points from the input to the store.", "This figure shows the gate.",
            "This diagram shows the gate.", "The figure shows the gate.", "The diagram shows the gate.",
            "Ten rysunek przedstawia bramę.", "Ten diagram przedstawia bramę.", "Rysunek przedstawia bramę.",
            "Diagram przedstawia bramę.", "Każda strzałka prowadzi od wejścia do magazynu."
        }
    )
    void acceptsAnExampleTitleOnlyWithTheSoleVisualAndExplicitExplanation(String explanation) {
        NativeVisual visual = this.visuals(
            ".Data transfer\n====\n" + DRAWING + "\n\n" + explanation + "\n===="
        ).getFirst();
        assertTrue(visual.origin().figure());
        assertEquals(Optional.of("Data transfer"), visual.caption().text());
        assertTrue(visual.caption().assessed());
    }

    @Test
    void leavesUnresolvedExampleExplanationOwnershipUnassessed() {
        NativeVisual visual = this.visuals(".Data transfer\n====\n" + DRAWING + "\n\nThe gate is open.\n====")
            .getFirst();
        assertTrue(visual.origin().figure());
        assertFalse(visual.caption().assessed());
        assertEquals(Optional.empty(), visual.caption().text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"----\nprint(1)\n----", "|===\n|Head\n|Value\n|===", IMAGE + "[Other]", "* An item"})
    void rejectsAnEnclosingTitleWhenAnotherStructuralContentDisqualifiesIt(String other) {
        NativeVisual visual = this.visuals(".Data transfer\n====\n" + DRAWING + "\n\n" + other + "\n====")
            .getFirst();
        assertTrue(visual.origin().figure());
        assertTrue(visual.caption().assessed());
        assertEquals(Optional.empty(), visual.caption().text());
    }

    @Test
    void keepsAnAttachedCaptionIndependentOfAnAmbiguousEnclosingExample() {
        NativeVisual visual = this.visuals(
            ".General example\n====\n.Data transfer\n" + DRAWING + "\n\nThe gate is open.\n===="
        ).getFirst();
        assertTrue(visual.caption().assessed());
        assertEquals(Optional.of("Data transfer"), visual.caption().text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"The following image is decorative.", "Poniższy obraz jest dekoracyjny."})
    void retainsExplicitDecorativeEvidenceWithoutInferringItFromEmptyAlt(String declaration) {
        List<NativeVisual> visuals = this.visuals(
            declaration + "\n\n" + IMAGE + "[alt=\"\"]\n\n"
                + IMAGE + "[alt=\"\",role=\"decorative\"]"
        );
        assertTrue(visuals.getFirst().image().orElseThrow().decorative());
        assertFalse(visuals.getLast().image().orElseThrow().decorative());
        assertFalse(visuals.getFirst().origin().figure());
        assertFalse(visuals.getLast().origin().figure());
    }

    @Test
    void keepsExistingReferenceContextConstructionUnassessed() {
        ReferenceContext nativeContext = this.document(IMAGE + "[Map]").markup().structure().orElseThrow().references();
        assertEquals(1, nativeContext.visuals().size());
        ReferenceContext legacy = new ReferenceContext(
            nativeContext.paragraphs(), nativeContext.documents(), nativeContext.scopes()
        );
        assertEquals(nativeContext.paragraphs(), legacy.paragraphs());
        assertEquals(nativeContext.documents(), legacy.documents());
        assertEquals(nativeContext.scopes(), legacy.scopes());
        assertEquals(List.of(), legacy.visuals());
        assertEquals(List.of(), new ReferenceContext(nativeContext.paragraphs(), nativeContext.documents()).visuals());
    }

    private List<NativeVisual> visuals(String body) {
        return this.document(body).markup().structure().orElseThrow().references().visuals();
    }

    @SneakyThrows
    private Document document(String body) {
        Path file = this.root.resolve("figure.adoc");
        Files.writeString(file, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
    }
}
