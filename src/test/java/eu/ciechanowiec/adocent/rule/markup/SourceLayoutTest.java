package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Source wrapping and common margins measured within actual native paragraphs and blocks.
 */
class SourceLayoutTest {

    private static final OneSentencePerLine WRAPPING = new OneSentencePerLine();

    private static final VerbatimFlushLeft MARGIN = new VerbatimFlushLeft();

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The clerk reads the report. The report is ready.\nThe clerk signs the report. The clerk leaves.",
            "The clerk reads the\nreport. The clerk signs the report.",
            "The clerk reads the report.\n\nThe clerk signs the report.",
            ". The clerk reads the report.\n. The clerk signs the report.",
            "Dr.\nSmith reads the report.",
            "The clerk reads the report.\nThe next line has no terminal mark",
            "[source,text]\n----\nThe clerk reads the report.\nThe clerk signs the report.\n----"
        }
    )
    void acceptsOrdinaryWrappingAndIndependentParagraphs(String body, @TempDir Path root) {
        assertEquals(List.of(), WRAPPING.findings(parsed(root, body, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The clerk reads the report.\nThe clerk signs the report.",
            ". The clerk reads the report.\nThe clerk signs the report.",
            "The clerk says \"Read the report.\"\nThe clerk says \"Sign the report.\"",
            "The clerk sees Dr. Smith.\nThe clerk signs the report.",
            "The clerk reads the report.footnote:[A note.]\nThe clerk signs the report.",
            "[cols=\"1\"]\n|===\n|The clerk reads the report.\nThe clerk signs the report.\n|===",
            "[cols=\"a\"]\n|===\na|. The clerk reads the report.\nThe clerk signs the report.\n|==="
        }
    )
    void rejectsOneCompleteSentencePerSourceLine(String body, @TempDir Path root) {
        assertEquals(1, WRAPPING.findings(parsed(root, body, Language.ENGLISH)).size());
    }

    @Test
    void rejectsPolishSentencePerLineProse(@TempDir Path root) {
        Document document = parsed(root, "Urząd przyjmuje dokumenty.\nUrząd wydaje decyzję.", Language.POLISH);
        assertEquals(1, WRAPPING.findings(document).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[source,text]\n----\n    first\n      second\n----",
            "[source,text]\n----\n\tfirst\n\t\tsecond\n----",
            "    first\n      second",
            "[source,text]\n----\nfirst\n----\n----\n    second\n----",
            "[source,text]\n----\n\n    first\n\n----",
            "[cols=\"a\"]\n|===\na|\n[source,text]\n----\n    first\n----\n|===",
            "[cols=\"a\"]\n|===\na|-----\n    ----\n    command\n-----\n|==="
        }
    )
    void rejectsEachNativeBlocksSharedMargin(String body, @TempDir Path root) {
        Document document = parsed(root, body, Language.ENGLISH);
        assertEquals(1, MARGIN.findings(document).size(), document.body().blocks().toString());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[source,text]\n----\nfirst\n    second\n----",
            "[source,text]\n-----\n----\n    first\n----\n-----",
            "[literal]\nfirst\n    second",
            "[source,text]\n----\n\n----",
            "[source,text]\n----\nfirst\n----\n----\nsecond\n----"
        }
    )
    void preservesRelativeIndentationAndInnerDelimiters(String body, @TempDir Path root) {
        assertEquals(List.of(), MARGIN.findings(parsed(root, body, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"----", "-----"})
    void retainsDelimiterLikeContentAndItsOriginalLocation(String delimiter, @TempDir Path root) {
        Document document = parsed(
            root, "[source,text]\n" + delimiter + "\n    ----\n    command\n" + delimiter,
            Language.ENGLISH
        );
        assertEquals(List.of("    ----", "    command"), document.body().blocks().getFirst().lines());
        assertEquals(
            document.body().blocks().getFirst().span().startLine(),
            MARGIN.findings(document).getFirst().span().startLine()
        );
    }

    @Test
    void leavesIndentationThatTheCellParserReadsAsOrdinaryProse(@TempDir Path root) {
        Document document = parsed(root, "[cols=\"a\"]\n|===\na|    first\n    second\n|===", Language.ENGLISH);
        assertEquals(List.of(), document.body().blocks());
        assertEquals(List.of(), MARGIN.findings(document));
    }

    @Test
    void retainsTheDiagnosticForAnEmptyUnterminatedBlock(@TempDir Path root) {
        Document document = parsed(root, "[source,text]\n----", Language.ENGLISH);
        assertTrue(MARGIN.findings(document).isEmpty());
        assertTrue(
            document.reading().diagnostics().stream().anyMatch(
                diagnostic -> diagnostic.message().contains("unterminated")
            )
        );
    }

    @Test
    void preservesOriginalIndentationInTheBlockModel(@TempDir Path root) {
        Document document = parsed(root, "    first\n      second", Language.ENGLISH);
        assertEquals(List.of("    first", "      second"), document.body().blocks().getFirst().lines());
        assertTrue(MARGIN.findings(document).getFirst().message().contains("4 shared"));
    }

    @SneakyThrows
    private static Document parsed(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Sample Document\n\n" + body);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.verified(input).orElseThrow(), language).model();
    }
}
