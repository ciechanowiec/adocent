package eu.ciechanowiec.adocent.rule.markup.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.NativeContent;
import eu.ciechanowiec.adocent.facts.parse.NativeFacts;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native JSON and HTTP source content is parsed as shown, from real native parses.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SourceSyntaxTest {

    private static final String INVALID = "{\"a\": 1,}";

    private static final String VALID = "{\"a\": 1}";

    private static final String DELIMITER = "\n----\n";

    private static final String JSON = "[source,json]";

    @TempDir
    private Path root;

    private final Language language;

    SourceSyntaxTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[source,json]", "[source,language=json]", "[source,json,subs=\"none\"]",
            ":source-language: json\n\n[source]"
        }
    )
    void rejectsInvalidJsonAndAcceptsItsValidControlUnderEveryNativeDeclaration(String declaration) {
        assertEquals(1, this.findings(declaration + DELIMITER + INVALID + DELIMITER).size());
        assertEquals(List.of(), this.findings(declaration + DELIMITER + VALID + DELIMITER));
    }

    @Test
    void rejectsJsonInADeclaredLiteralBlockAndACell() {
        String literal = "[source,json]\n....\n" + INVALID + "\n....\n\n";
        String cell = "|===\na|\n[source,json]\n----\n" + INVALID + "\n----\n|===\n";
        assertEquals(2, this.findings(literal + cell).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[source,jsonc]", "[source,JSON]", "[source,json,subs=\"attributes+\"]", "[source,json,subs=\"+quotes\"]",
            "[listing]", "[source,text]"
        }
    )
    void leavesBlocksWhoseShownContentOrLanguageIsNotAssessedAlone(String declaration) {
        assertEquals(List.of(), this.findings(declaration + DELIMITER + INVALID + DELIMITER));
    }

    @Test
    void leavesABlockWithANativeCalloutAloneAndChecksTheSameCommentWithoutTheMarker() {
        String content = "{\"a\": 1} // <1>";
        assertEquals(List.of(), this.findings(JSON + DELIMITER + content + DELIMITER + "<1> The value."));
        assertEquals(1, this.findings(JSON + DELIMITER + "{\"a\": 1} // one" + DELIMITER).size());
    }

    @Test
    void readsTheNativeContentAfterAConditionalRatherThanTheWrittenLines() {
        String written = """
            :flag:

            [source,json]
            ----
            {
            ifdef::flag[]
            "a": 1
            endif::[]
            ifndef::flag[]
            "b": 2,
            endif::[]
            }
            ----
            """;
        ParsedDocument document = this.parsed(written);
        NativeContent content = document.facts().blocks().getFirst().origin().content().orElseThrow();
        assertEquals("{\n\"a\": 1\n}", content.text());
        assertEquals(List.of(), new SourceSyntax().findings(document));
        ParsedDocument faulty = this.parsed(written.replace("\"a\": 1", "\"a\": 1,"));
        List<Finding> findings = new SourceSyntax().findings(faulty);
        assertEquals(
            List.of(faulty.document().body().blocks().getFirst().span().startLine()),
            findings.stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @Test
    void placesAJsonFindingAtItsContentLineWhenTheNativeContentEqualsTheWrittenLines() {
        ParsedDocument document = this.parsed("[source,json]\n----\n{\n  \"a\": 1\n  // omitted\n}\n----\n");
        Finding finding = new SourceSyntax().findings(document).getFirst();
        assertEquals(document.document().body().blocks().getFirst().span().startLine() + 2, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
        assertEquals(
            this.language == Language.POLISH
                ? "Blok kodu oznaczony jako json nie jest poprawnym JSON-em (wiersz treści 3, kolumna 3)"
                : "Source block declared as json is not valid JSON at content line 3, column 3",
            finding.message()
        );
    }

    @Test
    void rejectsTheIncompleteGuidelineRequestAndAcceptsItsResponse() {
        String request = """
            [source,http]
            ----
            POST /api/orders HTTP/1.1
            Host: shop.example.com
            Content-Type: application/json
            Authorization: Bearer eyJhbGciOi...

            {"customer_id": "C-4711", "items": [{"sku": "SKU-001", "quantity": 2}]}
            ----

            """;
        String response = """
            [source,http]
            ----
            HTTP/1.1 201 Created
            Location: /api/orders/ORD-2026-00471
            Content-Type: application/json

            {"order_number": "ORD-2026-00471"}
            ----
            """;
        ParsedDocument document = this.parsed(request + response);
        List<Finding> findings = new SourceSyntax().findings(document);
        assertEquals(
            List.of(document.document().body().blocks().getFirst().span().startLine() + 5),
            findings.stream().map(finding -> finding.span().startLine()).toList()
        );
        assertTrue(
            findings.getFirst().message().startsWith(
                this.language == Language.POLISH
                    ? "Blok kodu oznaczony jako http nie dzieli się na komunikaty HTTP/1.1"
                    : "Source block declared as http does not frame as HTTP/1.1"
            )
        );
    }

    @Test
    @SneakyThrows
    void placesAFindingInTheIncludedFileThatOwnsTheContent() {
        Files.writeString(this.root.resolve("body.json"), INVALID + "\n");
        ParsedDocument document = this.parsed("[source,json]\n----\ninclude::body.json[]\n----\n");
        Finding finding = new SourceSyntax().findings(document).getFirst();
        assertEquals(this.root.resolve("body.json"), this.root.resolve(finding.span().path()));
        assertEquals(1, finding.span().startLine());
    }

    @Test
    @SneakyThrows
    void placesAFindingAfterAnIncludeInsideTheBlockAtTheOuterLineThatHoldsIt() {
        Files.writeString(this.root.resolve("mid.json"), "\"b\": 2,\n\"c\": 3,\n");
        ParsedDocument document = this.parsed(
            "[source,json]\n----\n{\n\"a\": 1,\ninclude::mid.json[]\n\"d\": 4,\n}\n----\n"
        );
        Finding finding = new SourceSyntax().findings(document).getFirst();
        assertEquals(Path.of("document.adoc"), finding.span().path());
        assertEquals(9, finding.span().startLine());
    }

    @Test
    @SneakyThrows
    void placesAFindingInsideAnIncludeWithinTheBlockInTheIncludedFile() {
        Files.writeString(this.root.resolve("mid.json"), "\"b\": 2,\n\"c\" 3,\n");
        ParsedDocument document = this.parsed(
            "[source,json]\n----\n{\n\"a\": 1,\ninclude::mid.json[]\n\"d\": 4\n}\n----\n"
        );
        Finding finding = new SourceSyntax().findings(document).getFirst();
        assertEquals(Path.of("mid.json"), finding.span().path());
        assertEquals(2, finding.span().startLine());
    }

    @Test
    void leavesABlockWithoutNativeContentUnassessed() {
        ParsedDocument document = this.parsed(JSON + DELIMITER + INVALID + DELIMITER);
        NativeFacts facts = document.facts();
        NativeBlock read = facts.blocks().getFirst();
        BlockOrigin origin = read.origin();
        BlockOrigin contentless = new BlockOrigin(
            origin.position(), false, origin.style(), origin.language(), Optional.empty(), Optional.empty()
        );
        ParsedDocument rebuilt = new ParsedDocument(
            document.document(),
            new NativeFacts(
                facts.sourceRecords(), facts.headings(), List.of(new NativeBlock(read.block(), contentless)),
                facts.structure()
            )
        );
        assertEquals(1, new SourceSyntax().findings(document).size());
        assertEquals(List.of(), new SourceSyntax().findings(rebuilt));
    }

    @Test
    void copiesTheNativeSubstitutionsItWasGiven() {
        List<String> substitutions = new ArrayList<>(List.of("specialcharacters"));
        NativeContent content = new NativeContent(VALID, substitutions);
        substitutions.add("callouts");
        assertEquals(List.of("specialcharacters"), content.substitutions());
    }

    @ParameterizedTest
    @ValueSource(strings = {"rouge", "coderay", "highlight.js"})
    void readsTheShownContentUnderEverySelectedHighlighter(String highlighter) {
        String header = ":source-highlighter: " + highlighter + "\n:rouge-css: style\n";
        assertEquals(1, this.findings(header, JSON + DELIMITER + INVALID + DELIMITER).size());
        assertEquals(List.of(), this.findings(header, JSON + DELIMITER + VALID + DELIMITER));
        String request = "[source,http]" + DELIMITER + "POST /orders HTTP/1.1\nHost: shop.example.com\n\n{}"
            + DELIMITER;
        assertEquals(1, this.findings(header, request).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[source,json,subs=\"attributes+\"]", "[source,jsonc]"})
    void leavesAHighlightedBlockWhoseShownContentOrLanguageIsNotAssessedAlone(String declaration) {
        String header = ":source-highlighter: rouge\n:rouge-css: style\n";
        assertEquals(List.of(), this.findings(header, declaration + DELIMITER + INVALID + DELIMITER));
        String callout = JSON + DELIMITER + "{\"a\": 1,} // <1>" + DELIMITER + "<1> The value.";
        assertEquals(List.of(), this.findings(header, callout));
    }

    private List<Finding> findings(String body) {
        return this.findings("", body);
    }

    private List<Finding> findings(String header, String body) {
        return new SourceSyntax().findings(this.parsed(header, body));
    }

    private ParsedDocument parsed(String body) {
        return this.parsed("", body);
    }

    @SneakyThrows
    private ParsedDocument parsed(String header, String body) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Title\n" + header + "\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), this.language).parsed();
    }
}
