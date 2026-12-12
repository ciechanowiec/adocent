package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;

/**
 * DocBook the writer cannot read stops the conversion with an error naming what it is.
 */
class ReadingTest {

    @Test
    void refusesAnElementWithoutAReadingNamingItAndWhereItStands(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <bogus> inside <simpara>",
            refusal(root, "<simpara>a <bogus>raw</bogus></simpara>")
        );
    }

    @Test
    void refusesAnElementOfRunningTextStandingBetweenBlocks(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <anchor> inside <article>",
            refusal(root, "<anchor xml:id=\"a\"/>")
        );
    }

    @Test
    void refusesTextStandingBetweenBlocks(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert the DocBook text \"loose\" inside <section>",
            refusal(root, "<section><title>S</title> loose </section>")
        );
    }

    @Test
    void refusesAProcessingInstructionItDoesNotKnow(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert the DocBook processing instruction <?odd?> inside <simpara>",
            refusal(root, "<simpara>a<?odd x?></simpara>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook processing instruction <?odd?> inside <article>",
            refusal(root, "<?odd?>")
        );
    }

    @Test
    void passesOverTheInstructionsMarkingWhatTheConversionWritesOtherwise(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<?asciidoc-pagebreak?><simpara>a<?asciidoc-hr?>b</simpara>").body();
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr><w:r><w:t xml:space=\"preserve\">ab</w:t>"
                + "</w:r></w:p>\n",
            body
        );
    }

    @Test
    void describesANodeOfNoOtherKindByItsName() {
        Element root = XmlTree.root("<a><!--x--></a>".getBytes(StandardCharsets.UTF_8), "markup");
        assertEquals("node #comment", Instructions.described(root.getOwnerDocument().createComment("x")));
    }

    @Test
    void refusesARootOtherThanAnArticleOrABook(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class,
            () -> WrittenDocx.of(root, "<chapter xmlns=\"http://docbook.org/ns/docbook\"/>", "en-US")
        );
        assertEquals("The DOCX writer cannot convert a DocBook document whose root is <chapter>", refusal.getMessage());
    }

    @Test
    void refusesADocumentTypeDeclarationAndTheEntitiesItWouldDefine(@TempDir Path root) {
        String docbook = "<?xml version=\"1.0\"?><!DOCTYPE article [<!ENTITY x \"y\">]><article>&x;</article>";
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> WrittenDocx.of(root, docbook, "en-US")
        );
        assertTrue(
            String.valueOf(refusal.getMessage()).startsWith(
                "The DocBook the DOCX writer converts is not well-formed XML: "
            ),
            refusal.getMessage()
        );
    }

    @Test
    void refusesANamedEntityTheDocumentNeverDefines(@TempDir Path root) {
        assertTrue(
            refusal(root, "<simpara>a&mdash;b</simpara>").contains("\"mdash\""),
            "a named entity is refused by its name"
        );
    }

    @Test
    void refusesTwoReadingsRegisteredUnderOneName() {
        BlockElement reading = (_, _) -> List.of();
        FailedRunException refusal = assertThrows(
            FailedRunException.class,
            () -> Vocabulary.joined(List.of(Map.of("simpara", reading), Map.of("simpara", reading)))
        );
        assertEquals("Two DocBook readings are registered for the element <simpara>", refusal.getMessage());
    }

    @Test
    void readsBytesOfAnUnreadableTreeAsARefusal() {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> XmlTree.root("<a>".getBytes(StandardCharsets.UTF_8), "test markup")
        );
        assertTrue(
            String.valueOf(refusal.getMessage()).startsWith("The test markup is not well-formed XML"), refusal
                .getMessage()
        );
    }

    private static String refusal(Path root, String markup) {
        return String.valueOf(
            assertThrows(FailedRunException.class, () -> WrittenDocx.article(root, markup)).getMessage()
        );
    }
}
