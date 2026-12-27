package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Placement configuration changes PDF and Word preparation while HTML keeps its native note collection.
 */
class FootnoteExportTest {

    private static final Pattern ORDINARY_BODY = Pattern.compile("Ordinary body\\.");

    private static final Pattern FOOTNOTE = Pattern.compile("<footnote\\b");

    private static final String SOURCE = """
        = Ordinary notes

        First claim.footnote:shared[Ordinary body.]

        Second claim.footnote:shared[]

        Final body paragraph.
        """;

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    @SneakyThrows
    void keepsHtmlNotesAfterTheCompleteBody(FootnotePlacement placement, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Path config = root.resolve(".adocent/adocent.yaml");
        Files.writeString(config, Files.readString(config) + "convert:\n  footnotes: " + placement.value() + "\n");
        SafePath input = workspace.written(SOURCE);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(
            List.of(OutputFormat.HTML), OutputPlacement.beside()
        );
        String html = Files.readString(root.resolve("document.html"));
        assertTrue(html.indexOf("id=\"footnotes\"") > html.indexOf("Final body paragraph."), html);
        assertEquals(1, ORDINARY_BODY.matcher(html).results().count());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Second claim.footnote:shared[]", "Second `claimfootnote:shared[]`.",
            "[cols=\"a\"]\n|===\n|Second claim.footnote:shared[]\n|==="
        }
    )
    @SneakyThrows
    void expandsOrdinaryReusesForWordWithoutChangingTheSource(String reuse, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String source = SOURCE.replace("Second claim.footnote:shared[]", reuse);
        SafePath input = workspace.written(source);
        String docbook = new DocbookText(
            new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input)), true, true)
        ).rendered();
        assertEquals(2, FOOTNOTE.matcher(docbook).results().count(), docbook);
        assertFalse(docbook.contains("<footnoteref"), docbook);
        assertEquals(source, Files.readString(input.value()));
        assertEquals(2, ORDINARY_BODY.matcher(docbook).results().count(), docbook);
    }
}
