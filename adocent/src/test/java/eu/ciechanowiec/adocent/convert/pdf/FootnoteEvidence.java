package eu.ciechanowiec.adocent.convert.pdf;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Destinations, text and physical line positions read from a real converted PDF.
 *
 * @param root the isolated conversion directory
 */
record FootnoteEvidence(Path root) {

    JsonNode rendered(CharSequence source, FootnotePlacement placement) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(source);
        new PdfConversion(
            new SourceDocument(input),
            new CitationTree(
                new CitationReading(workspace.parsed(input)), false, placement == FootnotePlacement.FLOATING
            ),
            workspace.resources("convert:\n  footnotes: " + placement.value())
        ).into(root.resolve("notes.pdf"));
        return read();
    }

    @SneakyThrows
    JsonNode read() {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        StyledEngine.engine().requiring(workspace.carried("footnote-evidence.rb").value().toString());
        return new ObjectMapper().readTree(Files.readString(root.resolve("footnote-evidence.json")));
    }
}
