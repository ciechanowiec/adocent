package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentStructure;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.MarkedAbstract;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.api.ReferenceContext;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A natively marked abstract opens the document, and only a section heading, paragraph, list or earlier
 * marked abstract before it establishes that it does not.
 */
class OpeningAbstractTest {

    private static final int OPENING_LINE = 6;

    private static final int SUMMARY_LINE = 9;

    private static final int REPEATED_LINE = 18;

    private static final String TITLE = "= Title\n:toc: left\n:sectnums:\n\n";

    private static final String BLOCK = "[abstract]\nThe note describes when the park gate opens.\n\n";

    private static final String SECTION = "[abstract]\n== Summary\n\nThe note describes when the park gate opens.\n\n";

    private static final String GATE = "== Gate Hours\n\nThe park gate opens every morning.\n";

    @ParameterizedTest
    @ValueSource(
        strings = {
            BLOCK + GATE,
            SECTION + GATE,
            "[abstract]\n--\nThe note describes when the park gate opens.\n--\n\n" + GATE,
            "// A comment line.\n\n////\nA comment block.\n////\n\n" + BLOCK + GATE,
            "ifdef::backend-html5[]\n++++\n<meta name=\"kind\" content=\"note\">\n++++\nendif::[]\n\n" + BLOCK + GATE,
            "ifdef::never-set[]\nA paragraph the parser never reads.\nendif::[]\n\n" + BLOCK + GATE,
            ":note-kind: gate\n\n" + BLOCK + GATE,
            "[cols=\"1,1\",options=\"header\"]\n|===\n|Modified |Generated\n|Monday |Tuesday\n|===\n\n"
                + SECTION + GATE,
            "Owner:: Parks team\nStatus:: draft\n\n" + BLOCK + GATE,
            "NOTE: The note is a draft.\n\n" + BLOCK + GATE,
            GATE + "\n====\n[abstract]\nAn abstract written inside an example.\n====\n",
            GATE + "\n== Abstract\n\nA heading titled Abstract without the style.\n",
            "The park has one gate.\n\n" + GATE
        }
    )
    void acceptsAMarkedAbstractThatOpensTheDocumentAndUnmarkedOnes(String body, @TempDir Path root) {
        assertEquals(List.of(), new StructureWorkspace(root).raised(TITLE + body, new OpeningAbstract()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The park has one gate.\n\n" + BLOCK + GATE,
            GATE + "\n" + BLOCK,
            GATE + "\n" + SECTION,
            "* north gate\n* south gate\n\n" + BLOCK + GATE,
            ". north gate\n. south gate\n\n" + BLOCK + GATE,
            "ifndef::never-set[]\nA paragraph the parser reads.\nendif::[]\n\n" + BLOCK + GATE,
            GATE + "\n=== Winter Hours\n\n" + BLOCK
        }
    )
    void rejectsAMarkedAbstractAfterContent(String body, @TempDir Path root) {
        assertEquals(1, new StructureWorkspace(root).raised(TITLE + body, new OpeningAbstract()).size());
    }

    @Test
    void reportsEveryMarkedAbstractAfterTheFirstAtItsNativeLine(@TempDir Path root) {
        Document document = new StructureWorkspace(root).parsed(TITLE + BLOCK + SECTION + GATE + "\n" + SECTION);
        assertEquals(
            List.of(
                new MarkedAbstract(OPENING_LINE, true), new MarkedAbstract(SUMMARY_LINE, false),
                new MarkedAbstract(REPEATED_LINE, false)
            ),
            document.markup().structure().orElseThrow().references().abstracts()
        );
        assertEquals(
            List.of(SUMMARY_LINE, REPEATED_LINE),
            new OpeningAbstract().findings(document).stream().map(Finding::span).map(SourceSpan::startLine).toList()
        );
    }

    @Test
    void readsNothingFromAnUnassessedContext(@TempDir Path root) {
        Document parsed = new StructureWorkspace(root).parsed(TITLE + GATE + "\n" + BLOCK);
        MarkupIndex markup = parsed.markup();
        DocumentStructure structure = markup.structure().orElseThrow();
        ReferenceContext references = structure.references();
        ReferenceContext legacy = new ReferenceContext(
            references.paragraphs(), references.documents(), references.scopes(), references.visuals()
        );
        Document unassessed = new Document(
            parsed.language(), parsed.input(), parsed.reading(), parsed.body(),
            new MarkupIndex(
                markup.anchors(), markup.references(), markup.footnotes(), markup.bibliography(),
                Optional.of(
                    new DocumentStructure(
                        structure.bodies(), structure.lists(), structure.tables(), structure.cells(), legacy
                    )
                )
            ),
            parsed.source(), parsed.span()
        );
        assertEquals(1, new OpeningAbstract().findings(parsed).size());
        assertEquals(List.of(), legacy.abstracts());
        assertEquals(List.of(), new OpeningAbstract().findings(unassessed));
    }
}
