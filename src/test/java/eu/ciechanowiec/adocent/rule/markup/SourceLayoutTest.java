package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Source line breaks and common margins measured within actual native paragraphs and blocks.
 */
class SourceLayoutTest {

    private static final ParagraphLineBreak WRAPPING = new ParagraphLineBreak();

    private static final VerbatimFlushLeft MARGIN = new VerbatimFlushLeft();

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The clerk reads the report. The clerk signs the report.",
            "The clerk reads the report.\n\nThe clerk signs the report.",
            ". The clerk reads the report.\n. The clerk signs the report.",
            ". The clerk reads the report.\n+\nThe clerk signs the report.",
            "[verse]\nCentral office\nPO Box 11225\nLoughborough",
            "[verse]\n____\nCentral office\nPO Box 11225\n____",
            "[source,text]\n----\nThe clerk reads the report.\nThe clerk signs the report.\n----",
            "....\nThe clerk reads the report.\nThe clerk signs the report.\n....",
            "  The clerk reads the report.\n  The clerk signs the report.",
            "[cols=\"1\"]\n|===\n|The clerk reads the report.\nThe clerk signs the report.\n|===",
            ".Office hours\n[[hours]]\nThe office opens at nine.",
            "Office::\nThe office opens at nine.",
            "The office opens at nine. +",
            "////\nThe clerk reads the report.\nThe clerk signs the report.\n////"
        }
    )
    void acceptsProseOnOneLineAndBlocksThatKeepTheirLines(String body, @TempDir Path root) {
        assertEquals(List.of(), WRAPPING.findings(read(root, body, Language.ENGLISH)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiterString = "=>",
        quoteCharacter = '\'',
        textBlock = """
            The clerk reads the report.\\nThe clerk signs the report.                       => one sentence on each
            . The clerk reads the report.\\nThe clerk signs the report.                     => one sentence on each
            The clerk says "Read the report."\\nThe clerk says "Sign the report."           => one sentence on each
            The clerk sees Dr. Smith.\\nThe clerk signs the report.                         => one sentence on each
            The clerk reads the report.footnote:[A note.]\\nThe clerk signs the report.     => one sentence on each
            The clerk reads the\\nreport. The clerk signs the report.                       => spans 2
            Dr.\\nSmith reads the report.                                                   => spans 2
            The clerk reads the report.\\nThe next line has no terminal mark                => spans 2
            . The clerk reads the\\nreport and signs it.                                    => spans 2
            . The clerk reads the report.\\n+\\nThe clerk signs\\nthe report.               => spans 2
            NOTE: The clerk reads the\\nreport.                                             => spans 2
            [NOTE]\\n====\\nThe clerk reads the\\nreport.\\n====                            => spans 2
            ====\\nThe clerk reads the\\nreport.\\n====                                     => spans 2
            [source,text]\\n----\\nopen <1>\\n----\\n<1> The call opens\\nthe report.        => spans 2
            [cols="a"]\\n|===\\na|The clerk reads the\\nreport.\\n|===                     => spans 2
            [%hardbreaks]\\nCentral office\\nLoughborough                                  => spans 2
            // comment\\nThe clerk reads the\\n// comment\\nreport.                         => source lines; write it
            . Central office +\\nPO Box 11225 +\\nLoughborough                             => hard line break
            Important change +\\nThe office opens at nine.                                 => hard line break
            The office opens at nine. +\\nhttps://example.com[Office hours]                  => hard line break
            """
    )
    void rejectsProseWrittenOverMoreThanOneSourceLine(String body, String kind, @TempDir Path root) {
        List<Finding> findings = WRAPPING.findings(read(root, body.replace("\\n", "\n"), Language.ENGLISH));
        assertEquals(1, findings.size(), body);
        assertTrue(findings.getFirst().message().contains(kind), findings.getFirst().message());
    }

    @ParameterizedTest
    @CsvSource(
        delimiterString = "=>",
        quoteCharacter = '\'',
        textBlock = """
            Urząd przyjmuje dokumenty.\\nUrząd wydaje decyzję.                              => one sentence on each
            . Urząd przyjmuje dokumenty.\\nUrząd wydaje decyzję.                            => one sentence on each
            Serwer po wygenerowaniu\\ntokena wysyła odpowiedź.                              => spans 2
            Por.\\nart. 5 ustawy.                                                           => spans 2
            . Urząd przyjmuje\\ndokumenty i wydaje decyzję.                                 => spans 2
            . Urząd przyjmuje dokumenty.\\n+\\nUrząd wydaje\\ndecyzję.                      => spans 2
            UWAGA: Urząd przyjmuje\\ndokumenty.                                             => spans 2
            NOTE: Urząd przyjmuje\\ndokumenty.                                              => spans 2
            [source,text]\\n----\\notwórz <1>\\n----\\n<1> Wywołanie otwiera\\nraport.       => spans 2
            [cols="a"]\\n|===\\na|Urząd przyjmuje\\ndokumenty.\\n|===                      => spans 2
            . Urząd centralny +\\nskr. poczt. 11225 +\\nWarszawa                            => hard line break
            Ważna zmiana +\\nUrząd przyjmuje dokumenty od stycznia.                         => hard line break
            Urząd przyjmuje dokumenty. +\\nhttps://example.com[Godziny pracy]               => hard line break
            """
    )
    void rejectsPolishProseWrittenOverMoreThanOneSourceLine(String body, String kind, @TempDir Path root) {
        List<Finding> findings = WRAPPING.findings(read(root, body.replace("\\n", "\n"), Language.POLISH));
        assertEquals(1, findings.size(), body);
        assertTrue(findings.getFirst().message().contains(kind), findings.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Urząd przyjmuje dokumenty. Urząd wydaje decyzję.",
            ". Urząd przyjmuje dokumenty.\n+\nUrząd wydaje decyzję.",
            "[verse]\nUrząd centralny\nskr. poczt. 11225\nWarszawa",
            "[source,text]\n----\nUrząd przyjmuje dokumenty.\nUrząd wydaje decyzję.\n----",
            "[cols=\"1\"]\n|===\n|Urząd przyjmuje dokumenty.\nUrząd wydaje decyzję.\n|===",
            ".Godziny pracy\n[[godziny]]\nUrząd jest otwarty od dziewiątej.",
            "Urząd::\nUrząd jest otwarty od dziewiątej.",
            "Urząd jest otwarty od dziewiątej. +"
        }
    )
    void acceptsPolishProseOnOneLineAndBlocksThatKeepTheirLines(String body, @TempDir Path root) {
        assertEquals(List.of(), WRAPPING.findings(read(root, body, Language.POLISH)));
    }

    @Test
    void reportsOneFindingAtTheFirstLineOfTheParagraph(@TempDir Path root) {
        List<Finding> findings = WRAPPING.findings(
            read(root, ". Central office +\nPO Box 11225 +\nCrown House +\nLoughborough", Language.ENGLISH)
        );
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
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
        return parse(root, body, language).model();
    }

    @SneakyThrows
    private static ParsedDocument read(Path root, String body, Language language) {
        return parse(root, body, language).parsed();
    }

    @SneakyThrows
    private static DocumentParse parse(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Sample Document\n\n" + body);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.verified(input).orElseThrow(), language);
    }
}
