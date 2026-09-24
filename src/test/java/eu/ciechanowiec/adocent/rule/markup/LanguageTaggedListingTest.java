package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.BlockOrigin;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentBody;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native source identity and resolved tag presence remain independent of rendering capability.
 */
class LanguageTaggedListingTest {

    private static final String SOURCE = "source";

    private static final String PYTHON = "python";

    private static final String CONTENT = "print(1)";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"[source]", "[source,\"\"]", "[source,\" \"]", "[source,language=\" \"]"})
    void rejectsMissingAndBlankTagsWithoutLosingNativeSourceIdentity(String attributes) {
        Document document = this.parsed(attributes + "\n----\n" + CONTENT + "\n----");
        Block block = document.body().blocks().getFirst();
        assertEquals(Optional.of(SOURCE), block.origin().orElseThrow().style());
        assertTrue(block.languageTag().orElse("").isBlank());
        assertEquals(1, new LanguageTaggedListing().findings(document).size());
        assertEquals(block.span(), new LanguageTaggedListing().findings(document).getFirst().span());
    }

    @Test
    void usesNativeResolutionAndPositionalPrecedenceAtEachOccurrence() {
        Document document = this.parsed(
            ":tag: python\n\n[source,{tag}]\n----\n" + CONTENT + "\n----\n\n"
                + ":tag:\n\n[source,{tag}]\n----\n" + CONTENT + "\n----\n\n"
                + "[source,python,language=notalanguage]\n----\n" + CONTENT + "\n----\n\n"
                + "[source,language=python]\n----\n" + CONTENT + "\n----"
        );
        assertEquals(
            List.of(Optional.of(PYTHON), Optional.empty(), Optional.of(PYTHON), Optional.of(PYTHON)),
            document.body().blocks().stream().map(Block::languageTag).toList()
        );
        assertEquals(
            List.of(Optional.of(SOURCE)), document.body().blocks().stream()
                .map(block -> block.origin().orElseThrow().style()).distinct().toList()
        );
        assertEquals(1, new LanguageTaggedListing().findings(document).size());
        assertEquals(
            document.body().blocks().get(1).span(), new LanguageTaggedListing().findings(document).getFirst().span()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"text", "python", "py", "notalanguage"})
    void checksPresenceWithoutCertifyingLanguageMembership(String tag) {
        Document document = this.parsed("[source," + tag + "]\n----\n" + CONTENT + "\n----");
        assertEquals(Optional.of(tag), document.body().blocks().getFirst().languageTag());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void retainsDefaultLanguageAndCloakedLiteralSourceIdentity() {
        Document document = this.parsed(
            ":source-language: python\n\n----\n" + CONTENT + "\n----\n\n"
                + "[source]\n....\n" + CONTENT + "\n...."
        );
        assertEquals(2, document.body().blocks().size());
        assertEquals(
            List.of(Optional.of(PYTHON), Optional.of(PYTHON)),
            document.body().blocks().stream().map(Block::languageTag).toList()
        );
        assertEquals(
            List.of(Optional.of(SOURCE)), document.body().blocks().stream()
                .map(block -> block.origin().orElseThrow().style()).distinct().toList()
        );
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void doesNotInferCodeFromListingDelimitersOrPrintedAttributes() {
        Document document = this.parsed(
            "----\n" + CONTENT + "\n----\n\n....\nready\n....\n\n"
                + "[source,asciidoc]\n-----\n[source]\n----\n" + CONTENT + "\n----\n-----"
        );
        assertEquals(3, document.body().blocks().size());
        assertEquals(
            List.of(Optional.of("listing"), Optional.of("literal"), Optional.of(SOURCE)),
            document.body().blocks().stream().map(block -> block.origin().orElseThrow().style()).toList()
        );
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    @SneakyThrows
    void retainsEachIncludedOccurrenceAndItsPhysicalContentOwner() {
        Files.writeString(this.root.resolve("code.adoc"), "[source,{tag}]\n----\n" + CONTENT + "\n----\n");
        Document document = this.parsed(
            ":tag: python\n\ninclude::code.adoc[]\n\n:tag:\n\ninclude::code.adoc[]"
        );
        List<Block> blocks = document.body().blocks();
        assertEquals(2, blocks.size());
        assertEquals(blocks.getFirst().span(), blocks.getLast().span());
        assertEquals(Path.of("code.adoc"), blocks.getLast().span().path());
        assertEquals(3, blocks.getLast().span().startLine());
        assertTrue(
            blocks.getFirst().origin().orElseThrow().position() < blocks.getLast().origin().orElseThrow().position()
        );
        assertEquals(1, new LanguageTaggedListing().findings(document).size());
        assertEquals(blocks.getLast().span(), new LanguageTaggedListing().findings(document).getFirst().span());
    }

    @Test
    void retainsNativeSourceStyleAndPhysicalContentWithinAParsedCell() {
        Document document = this.parsed("[cols=\"a\"]\n|===\n|[source,python]\n----\n" + CONTENT + "\n----\n|===");
        Block block = document.body().blocks().getFirst();
        assertEquals(Optional.of(SOURCE), block.origin().orElseThrow().style());
        assertEquals(Optional.of(PYTHON), block.languageTag());
        assertEquals(7, block.span().startLine());
        assertEquals(List.of(CONTENT), block.lines());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void keepsAnEmptyVerbatimBlockWithoutInventingContentOrigin() {
        Document document = this.parsed("----\n----");
        Block block = document.body().blocks().getFirst();
        assertEquals(List.of(), block.lines());
        assertEquals(Optional.empty(), block.origin());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void preservesLegacyConstructionWithoutInventingCodeIntentOrLosingDiagramIdentity() {
        Document original = this.parsed("[source]\n----\n" + CONTENT + "\n----");
        Block parsed = original.body().blocks().getFirst();
        Block legacy = new Block(parsed.kind(), parsed.languageTag(), parsed.lines(), parsed.span());
        BlockOrigin origin = new BlockOrigin(5, true);
        assertTrue(legacy.origin().isEmpty());
        assertTrue(origin.style().isEmpty());
        assertTrue(origin.language().isEmpty());
        assertTrue(new BlockOrigin(5, true, Optional.of(SOURCE)).language().isEmpty());
        assertFalse(parsed.origin().orElseThrow().diagram());
        Block drawing = new Block(
            parsed.kind(), parsed.languageTag(), parsed.lines(), parsed.span(), Optional.of(origin)
        );
        DocumentBody body = new DocumentBody(List.of(), List.of(), List.of(), List.of(legacy, drawing), List.of());
        Document document = new Document(
            original.language(), original.input(), original.reading(), body, original.markup(), original.source(),
            original.span()
        );
        assertEquals(List.of(drawing), body.diagrams());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @SneakyThrows
    private Document parsed(String body) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
    }
}
