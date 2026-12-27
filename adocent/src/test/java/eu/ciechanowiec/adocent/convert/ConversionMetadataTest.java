package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.pdf.StyledEngine;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Converted metadata omits converter identification while retaining document attribution and text.
 */
class ConversionMetadataTest {

    private static final String TITLE = "Export Metadata";

    private static final String AUTHOR = "Alex Example";

    private static final String SUBJECT = "A metadata control";

    private static final String KEYWORDS = "export, metadata";

    private static final String PUBLISHER = "Example Press";

    private static final String BODY = "Asciidoctor is named in the document.";

    private static final String SOURCE = """
        = Export Metadata
        Alex Example <alex@example.test>
        :subject: A metadata control
        :description: A metadata control
        :keywords: export, metadata
        :publisher: Example Press
        %s
        Asciidoctor is named in the document.

        ----
        <meta name="generator" content="Asciidoctor example">
        ----
        """;

    @ParameterizedTest
    @ValueSource(strings = {"", ":htmlsyntax: xml\n", ":reproducible:\n"})
    @SneakyThrows
    void omitsHtmlGeneratorWithoutChangingDocumentMetadataOrText(String attributes, @TempDir Path root) {
        converted(root, attributes, OutputFormat.HTML);
        String html = Files.readString(root.resolve("document.html"));
        String head = html.substring(0, html.indexOf("</head>"));
        assertFalse(head.contains("name=\"generator\""), head);
        assertTrue(head.contains("<title>" + TITLE + "</title>"), head);
        assertTrue(head.contains("name=\"author\" content=\"" + AUTHOR + "\""), head);
        assertTrue(head.contains("name=\"description\" content=\"" + SUBJECT + "\""), head);
        assertTrue(head.contains("name=\"keywords\" content=\"" + KEYWORDS + "\""), head);
        assertTrue(html.contains("mailto:alex@example.test"), html);
        assertTrue(html.contains(BODY), html);
        assertTrue(html.contains("&lt;meta name=\"generator\" content=\"Asciidoctor example\"&gt;"), html);
        assertEquals(SOURCE.formatted(attributes), Files.readString(root.resolve("document.adoc")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ":reproducible:\n", ":producer: Asciidoctor custom\n"})
    @SneakyThrows
    void omitsPdfProducerWithoutChangingDocumentMetadataOrText(String attributes, @TempDir Path root) {
        ConvertWorkspace workspace = converted(root, attributes, OutputFormat.PDF);
        StyledEngine.engine().requiring(workspace.carried("metadata.rb").value().toString());
        JsonNode evidence = new ObjectMapper().readTree(Files.readString(root.resolve("metadata.json")));
        JsonNode info = evidence.get("info");
        assertEquals("", info.get("Producer").asString());
        assertEquals(TITLE, info.get("Title").asString());
        assertEquals(AUTHOR, info.get("Author").asString());
        assertEquals(SUBJECT, info.get("Subject").asString());
        assertEquals(KEYWORDS, info.get("Keywords").asString());
        assertEquals(PUBLISHER, info.get("Creator").asString());
        assertTrue(evidence.get("text").asString().contains(BODY), evidence.toString());
        assertEquals(SOURCE.formatted(attributes), Files.readString(root.resolve("document.adoc")));
    }

    private static ConvertWorkspace converted(Path root, String attributes, OutputFormat format) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(SOURCE.formatted(attributes));
        new ConversionRun(ProjectRuleSet.of(root), input).produced(Set.of(format), OutputPlacement.beside());
        return workspace;
    }
}
