package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.convert.tree.LegalQuotationFixture;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/**
 * The PDF draws recognized legal digits above the baseline while ordinary article digits stay on it.
 */
@ParameterizedClass
@EnumSource(Language.class)
class LegalQuotationPdfTest {

    private static final double NOTE_SIZE = 8;

    private final Language language;

    LegalQuotationPdfTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void drawsRaisedLegalDigitsAndLiteralQuotationMarkers(FootnotePlacement placement, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = LegalQuotationFixture.written(
            workspace, this.language, LegalQuotationFixture.citation("art. 212, art. 300^97^; _literal_ + x^2^.")
        );
        new PdfConversion(
            new SourceDocument(input, this.language),
            new CitationTree(
                new CitationReading(workspace.parsed(input)), false, placement == FootnotePlacement.FLOATING
            ),
            workspace.resources("convert:\n  footnotes: " + placement.value())
        ).into(root.resolve("notes.pdf"));
        JsonNode evidence = new FootnoteEvidence(root).read();
        List<JsonNode> runs = evidence.get("pages").valueStream().flatMap(page -> page.get("runs").valueStream())
            .toList();
        JsonNode raised = runs.stream().filter(run -> "97".equals(run.get("text").asString())).findFirst()
            .orElseThrow();
        JsonNode ordinary = runs.stream().filter(run -> run.get("text").asString().contains("212"))
            .findFirst().orElseThrow();
        assertTrue(raised.get("size").asDouble() < ordinary.get("size").asDouble(), raised.toString());
        assertTrue(raised.get("y").asDouble() > ordinary.get("y").asDouble(), raised.toString());
        assertEquals(NOTE_SIZE, ordinary.get("size").asDouble());
        String visible = evidence.get("pages").valueStream().map(page -> page.get("text").asString())
            .reduce("", String::concat);
        assertTrue(visible.contains("_literal_ + x^2^"), visible);
        assertFalse(visible.contains("300^97^"), visible);
        assertEquals(1, evidence.get("destinations").get("_footnotedef_1").get("page").asInt());
    }
}
