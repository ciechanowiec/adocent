package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.BodyParagraph;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.DocumentStructure;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.ListMember;
import eu.ciechanowiec.adocent.api.ParsedHeading;
import eu.ciechanowiec.adocent.api.ReferenceContext;
import java.nio.file.Path;
import java.util.List;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NativeReferenceFactsTest {

    @Test
    void preservesWrappedReferenceWordingInNativeRendering(@TempDir Path root) {
        DocumentSource source = new Fixtures(root).sources(
            """
                = Title

                See xref:#żółć[the defined
                term] and <<żółć,
                the same term>>.

                [[żółć]]A defined term.
                """
        );
        String html = new AsciidoctorEngine().converted(
            source.text(),
            Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertTrue(html.contains("href=\"#żółć\""), html);
        assertTrue(html.contains("the defined\nterm</a>"), html);
        assertTrue(html.contains("the same term</a>"), html);
        assertFalse(html.contains("xref:"), html);
    }

    @Test
    void preservesExplicitCrossDocumentAddressesInNativeRendering(@TempDir Path root) {
        DocumentSource source = new Fixtures(root).sources(
            """
                = Title

                [[target]]
                == Target

                See xref:part.adoc#target[the target].
                """
        );
        String html = new AsciidoctorEngine().converted(
            source.text(), Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertTrue(html.contains("href=\"part.html#target\""), html);
        assertFalse(html.contains("href=\"#target\""), html);
    }

    @Test
    void retainsGeneratedIdentifiersAndNativeAppendixRoles(@TempDir Path root) {
        Document document = new Fixtures(root).parsed(
            "book.adoc", """
                = Title
                :idprefix: generated-
                :idseparator: -

                == Payment Dates

                [appendix]
                [[terms]]
                == Extra Terms
                """, Language.ENGLISH
        );
        assertEquals(
            "generated-payment-dates", document.reading().headings().orElseThrow().get(1)
                .identifier().orElseThrow()
        );
        assertFalse(document.reading().headings().orElseThrow().get(1).appendix());
        assertTrue(document.reading().headings().orElseThrow().get(2).appendix());
    }

    @Test
    void retainsTheActualFinalColumnOfADirectBodyAcrossAnInclude(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        String continuation = "The continuation is considerably longer.";
        fixtures.written("continuation.adoc", continuation + "\n");
        Document document = fixtures.parsed(
            "book.adoc", "= Title\n\nA.\ninclude::continuation.adoc[]\n",
            Language.ENGLISH
        );
        BodyParagraph body = document.markup().structure().orElseThrow().bodies().stream()
            .flatMap(group -> group.paragraphs().stream()).findFirst().orElseThrow();
        assertEquals(2, body.lineCount());
        assertEquals(continuation.length(), body.lastColumn());
        assertEquals(2, body.paragraph().span().endColumn());
        assertEquals(2, new BodyParagraph(body.paragraph(), body.position(), body.lineCount()).lastColumn());
    }

    @Test
    void preservesLegacyStructuralAndHeadingConstruction(@TempDir Path root) {
        Document document = new Fixtures(root).parsed(
            "book.adoc",
            "= Title\n\n[[part]]\n== Part\n\n. One item.\n. Another item.\n", Language.ENGLISH
        );
        DocumentStructure nativeStructure = document.markup().structure().orElseThrow();
        DocumentStructure legacy = new DocumentStructure(
            nativeStructure.bodies(), nativeStructure.lists(),
            nativeStructure.tables(), nativeStructure.cells()
        );
        assertEquals(nativeStructure.lists(), legacy.lists());
        assertEquals(new ReferenceContext(List.of(), List.of()), legacy.references());
        ParsedHeading nativeHeading = document.reading().headings().orElseThrow().getLast();
        ParsedHeading heading = new ParsedHeading(
            nativeHeading.position(), nativeHeading.rendered(),
            nativeHeading.identifier(), nativeHeading.appendix()
        );
        assertEquals(nativeHeading.identifier(), heading.identifier());
        assertTrue(heading.referenceText().isEmpty());
        ListMember member = nativeStructure.lists().getFirst().items().getFirst();
        assertEquals(List.of(), new ListMember(member.item(), member.position(), false).blockKinds());
        assertEquals(List.of("unassessed"), new ListMember(member.item(), member.position(), true).blockKinds());
    }
}
