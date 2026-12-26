package eu.ciechanowiec.adocent.rule.markup.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Text the selected Rouge highlighter lexes as an error is reported, from real native parses.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SourceHighlightingTest {

    private static final String ROUGE = ":source-highlighter: rouge\n:rouge-css: style\n";

    private static final String DELIMITER = "\n----\n";

    private static final int PORT_COLUMN = 11;

    private static final String HEADER_ONLY = "[source,http]" + DELIMITER + "Accept: text/html" + DELIMITER;

    @TempDir
    private Path root;

    private final Language language;

    SourceHighlightingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            http | Accept: text/html                | HTTP/1.1 200 OK\\nAccept: text/html
            json | port = 8080                      | {"port": 8080}
            ini  | [server                          | [server]
            json | {"id": 7} x                      | {"id": 7}
            """
    )
    void rejectsWhatRougeLexesAsAnErrorAndAcceptsItsControl(String tag, String broken, String control) {
        String declaration = "[source," + tag + "]";
        assertEquals(1, this.findings(ROUGE, declaration + DELIMITER + unescaped(broken) + DELIMITER).size());
        assertEquals(List.of(), this.findings(ROUGE, declaration + DELIMITER + unescaped(control) + DELIMITER));
    }

    @Test
    void placesTheFindingAtTheFaultyContentLineAndNamesItsColumn() {
        List<Finding> later = this.findings(ROUGE, "[source,json]" + DELIMITER + "{\n  \"id\": 7\n}\nport" + DELIMITER);
        assertEquals(List.of(10), later.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(List.of(this.jsonMessage(4, 1)), later.stream().map(Finding::message).toList());
        List<Finding> within = this.findings(ROUGE, "[source,json]" + DELIMITER + "{\"id\": 7, port}" + DELIMITER);
        assertEquals(List.of(this.jsonMessage(1, PORT_COLUMN)), within.stream().map(Finding::message).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"id\": 7} // <1>", "{\"id\": 7} <1>"})
    void readsTheTextWithoutTheCalloutMarksThatRenderingTakesOut(String line) {
        String block = "[source,json]" + DELIMITER + line + DELIMITER + "<1> The value.";
        assertEquals(List.of(), this.findings(ROUGE, block));
    }

    @Test
    void rejectsAnErrorInADeclaredLiteralBlockAndACell() {
        String literal = "[source,http]\n....\nAccept: text/html\n....\n\n";
        String cell = "|===\na|\n" + HEADER_ONLY + "|===\n";
        assertEquals(2, this.findings(ROUGE, literal + cell).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ":source-highlighter: coderay\n", ":source-highlighter: highlight.js\n"})
    void leavesTheBlockAloneUnderAnyOtherSelection(String header) {
        assertEquals(List.of(), this.findings(header, HEADER_ONLY));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[source,http,subs=\"attributes+\"]", "[source,adocentdemo]", "[listing]", "[source,http,subs=\"none\"]"
        }
    )
    void leavesBlocksWhoseTextOrLexerIsNotAssessedAlone(String declaration) {
        assertEquals(List.of(), this.findings(ROUGE, declaration + DELIMITER + "Accept: text/html" + DELIMITER));
    }

    @Test
    void refusesAnAuthoredAttributeInPlaceOfTheEvidence() {
        String block = "[source,json,adocent-highlight-error=yes]" + DELIMITER + "{\"id\": 7}" + DELIMITER;
        assertEquals(List.of(), this.findings(ROUGE, block));
    }

    private String jsonMessage(int line, int column) {
        return WordingCatalog.carried().formatted(
            MarkupBlockMessage.HIGHLIGHT_ERROR, this.language, "json", line, column
        );
    }

    private static String unescaped(String text) {
        return text.replace("\\n", "\n");
    }

    private List<Finding> findings(String header, String body) {
        return new SourceHighlighting().findings(this.parsed(header, body));
    }

    @SneakyThrows
    private ParsedDocument parsed(String header, String body) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Title\n" + header + "\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), this.language).parsed();
    }
}
