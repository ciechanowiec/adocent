package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AnchorTextTest {

    private static final String DOCUMENT = """
        = Title

        [[intro]]
        == The Opening Part

        A reader meets the [[init-resource,an initialization resource]] here.

        == Sources

        * [[[web-source]]] Example Source
        """;

    @Test
    void readsASectionAsTheHeadingItIsNamedBy(@TempDir Path workspace) {
        assertEquals(Optional.of("The Opening Part"), AnchorText.of(parsed(workspace).document()).at("intro"));
    }

    @Test
    void readsAnAnchorAsTheReferenceTextItDeclares(@TempDir Path workspace) {
        assertEquals(
            Optional.of("an initialization resource"),
            AnchorText.of(parsed(workspace).document()).at("init-resource")
        );
    }

    /*
     * A reference to a bibliography entry renders as the bracketed key rather than as wording, so the
     * entry supplies no words however plainly it names itself.
     */
    @Test
    void readsNothingOfAPlaceThatSuppliesNoWording(@TempDir Path workspace) {
        AnchorText anchors = AnchorText.of(parsed(workspace).document());
        assertEquals(Optional.empty(), anchors.at("web-source"));
        assertEquals(Optional.empty(), anchors.at("other.adoc#absent"));
    }

    @Test
    void readsNothingAtAllOfADocumentThatIsNotAtHand() {
        assertTrue(AnchorText.none().shown().isEmpty());
        assertEquals(Optional.empty(), AnchorText.none().at("intro"));
    }

    private static ParsedDocument parsed(Path workspace) {
        return new Fixtures(workspace).parsed("README.adoc", DOCUMENT, Language.ENGLISH);
    }
}
