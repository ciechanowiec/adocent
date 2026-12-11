package eu.ciechanowiec.adocent.rule.structure.heading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.DocumentStructure;
import eu.ciechanowiec.adocent.facts.parse.MarkedAbstract;
import eu.ciechanowiec.adocent.facts.parse.NativeFacts;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ReferenceContext;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A natively marked abstract opens the document, and only a section heading, paragraph, list or earlier
 * marked abstract before it establishes that it does not.
 */
@ParameterizedClass
@EnumSource(Language.class)
class OpeningAbstractTest {

    private static final int OPENING_LINE = 6;

    private static final int SUMMARY_LINE = 9;

    private static final int REPEATED_LINE = 18;

    private static final String TITLE = "= Title\n:toc: left\n:sectnums:\n\n";

    private static final String BLOCK = "[abstract]\nThe note describes when the park gate opens.\n\n";

    private static final String SECTION = "[abstract]\n== Summary\n\nThe note describes when the park gate opens.\n\n";

    private static final String GATE = "== Gate Hours\n\nThe park gate opens every morning.\n";

    private final Language language;

    OpeningAbstractTest(Language language) {
        this.language = language;
    }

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
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(TITLE + body, new OpeningAbstract())
        );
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
        assertEquals(1, new StructureWorkspace(root, this.language).raised(TITLE + body, new OpeningAbstract()).size());
    }

    @Test
    void reportsEveryMarkedAbstractAfterTheFirstAtItsNativeLine(@TempDir Path root) {
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(
            TITLE + BLOCK + SECTION + GATE + "\n" + SECTION
        );
        assertEquals(
            List.of(
                new MarkedAbstract(OPENING_LINE, true), new MarkedAbstract(SUMMARY_LINE, false),
                new MarkedAbstract(REPEATED_LINE, false)
            ),
            document.facts().structure().references().abstracts()
        );
        assertEquals(
            List.of(SUMMARY_LINE, REPEATED_LINE),
            new OpeningAbstract().findings(document).stream().map(Finding::span).map(SourceSpan::startLine).toList()
        );
    }

    @Test
    void readsNothingFromAContextWithoutMarkedAbstracts(@TempDir Path root) {
        ParsedDocument parsed = new StructureWorkspace(root, this.language).parsed(TITLE + GATE + "\n" + BLOCK);
        NativeFacts facts = parsed.facts();
        DocumentStructure structure = facts.structure();
        ReferenceContext references = structure.references();
        ReferenceContext unmarked = new ReferenceContext(
            references.paragraphs(), references.documents(), references.scopes(), references.visuals(), List.of()
        );
        ParsedDocument unassessed = new ParsedDocument(
            parsed.document(),
            new NativeFacts(
                facts.sourceRecords(), facts.headings(), facts.blocks(),
                new DocumentStructure(
                    structure.bodies(), structure.lists(), structure.tables(), structure.cells(), unmarked,
                    structure.anchors(), structure.descriptionTerms()
                )
            )
        );
        assertEquals(1, new OpeningAbstract().findings(parsed).size());
        assertEquals(List.of(), new OpeningAbstract().findings(unassessed));
    }
}
