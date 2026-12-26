package eu.ciechanowiec.adocent.rule.markup.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bold headers belong to one actual attached ordered-item occurrence.
 */
@ParameterizedClass
@EnumSource(Language.class)
class NativeParagraphHeaderTest {

    private static final ParagraphHeaderCase CASING = new ParagraphHeaderCase(new Vocabulary(Set.of()));

    private final Language language;

    NativeParagraphHeaderTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Scope", "New York", "Access to New York", "API access", "The `itemCount` setting",
            "The `*.csv` files"}
    )
    void acceptsSentenceCaseNamesAndIdentifiers(String header, @TempDir Path root) {
        ParsedDocument document = parsed(
            root, ". *" + header + "*\n+\nThe paragraph explains the term.\n. Another paragraph."
        );
        assertEquals(List.of(), new InlineFormatting().findings(document));
        assertEquals(List.of(), CASING.findings(document));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"*Scope*", "* *Scope*\n+\nBody text.", ". *Scope*", ". *Scope* Body text.", ". *Scope*\nBody text.",
            "[cols=\"1\"]\n|===\n|*Scope*\n|==="}
    )
    void rejectsBoldWithoutItsActualHeaderOwner(String body, @TempDir Path root) {
        assertEquals(1, new InlineFormatting().findings(parsed(root, body)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"scope", "Document Scope", "Scope."})
    void rejectsHeaderCaseAndTerminalPeriod(String header, @TempDir Path root) {
        assertEquals(
            1, CASING.findings(parsed(root, ". *" + header + "*\n+\nThe body follows.\n. Another paragraph.")).size()
        );
    }

    @Test
    void acceptsNestedBodyOwnership(@TempDir Path root) {
        assertEquals(
            List.of(), new InlineFormatting().findings(
                parsed(root, ". *Scope*\n.. First child.\n.. Second child.\n. Sibling.")
            )
        );
    }

    @Test
    void separatesValidAndInvalidBoldOnOneTableLine(@TempDir Path root) {
        String body = "[cols=\"a,a\"]\n|===\na|. *Scope*\n+\nThe body follows.\n. Another paragraph. a|*Unowned*\n|===";
        assertEquals(1, new InlineFormatting().findings(parsed(root, body)).size());
    }

    @Test
    @SneakyThrows
    void retainsRepeatedIncludeOccurrenceOwnership(@TempDir Path root) {
        Files.writeString(root.resolve("header.adoc"), ". *Scope*\n");
        String body
            = """
                include::header.adoc[]
                +
                The attached body follows.
                . Sibling.

                == Another \
                Section

                include::header.adoc[]
                . Sibling.""";
        assertEquals(1, new InlineFormatting().findings(parsed(root, body)).size());
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String body) {
        Path file = root.resolve("document.adoc");
        Files.writeString(
            file, "= Title\n\n" + (this.language == Language.POLISH ? body.replace("Document Scope", "Zakres Dokumentu")
                : body) + "\n"
        );
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), this.language).parsed();
    }

    @Test
    void rejectsAbsorbedBodyTextDespiteAnotherAttachedParagraph(@TempDir Path root) {
        String body = ". *Scope*\nThe absorbed body follows.\n+\nA real continuation follows.\n. Sibling.";
        assertEquals(1, new InlineFormatting().findings(parsed(root, body)).size());
    }

    @Test
    void doesNotExemptBoldBeforeAnotherCellsRealHeader(@TempDir Path root) {
        String body = "[cols=\"a,a\"]\n|===\na|*Unowned* a|. *Scope*\n+\nThe body follows.\n. Another paragraph.\n|===";
        assertEquals(
            List.of(3), new InlineFormatting().findings(parsed(root, body)).stream()
                .map(finding -> finding.span().startColumn()).toList()
        );
    }

    @Test
    @SneakyThrows
    void rejectsAnAbsorbedBodyAcrossAnIncludeBoundary(@TempDir Path root) {
        Files.writeString(root.resolve("header.adoc"), ". *Scope*\n");
        ParsedDocument document = parsed(
            root,
            "include::header.adoc[]\nThe absorbed body follows.\n+\nA real continuation.\n. Sibling."
        );
        Paragraph header = document.document().body().listItems().getFirst().header().orElseThrow();
        assertEquals("*Scope* The absorbed body follows.", header.text());
        assertEquals(header.span().startLine(), header.span().endLine());
        assertEquals(
            List.of("header.adoc:1:3"), new InlineFormatting().findings(document).stream()
                .map(
                    finding -> finding.span().path() + ":" + finding.span().startLine() + ":" + finding.span()
                        .startColumn()
                ).toList()
        );
    }

    @Test
    void rejectsLiteralTextOutsideTheBoldHeader(@TempDir Path root) {
        String body = ". *Scope* `body`\n+\nThe continuation follows.\n. Sibling.";
        assertEquals(1, new InlineFormatting().findings(parsed(root, body)).size());
    }
}
