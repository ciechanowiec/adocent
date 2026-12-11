package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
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
        ParsedDocument document = new Fixtures(root).parsed(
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
            "generated-payment-dates", document.facts().headings().get(1)
                .identifier().orElseThrow()
        );
        assertFalse(document.facts().headings().get(1).appendix());
        assertTrue(document.facts().headings().get(2).appendix());
    }

    @Test
    void retainsTheActualFinalColumnOfADirectBodyAcrossAnInclude(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        String continuation = "The continuation is considerably longer.";
        fixtures.written("continuation.adoc", continuation + "\n");
        ParsedDocument document = fixtures.parsed(
            "book.adoc", "= Title\n\nA.\ninclude::continuation.adoc[]\n",
            Language.ENGLISH
        );
        BodyParagraph body = document.facts().structure().bodies().stream()
            .flatMap(group -> group.paragraphs().stream()).findFirst().orElseThrow();
        assertEquals(2, body.lineCount());
        assertEquals(continuation.length(), body.lastColumn());
        assertEquals(2, body.paragraph().span().endColumn());
    }
}
