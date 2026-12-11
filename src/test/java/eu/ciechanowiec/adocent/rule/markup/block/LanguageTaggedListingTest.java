package eu.ciechanowiec.adocent.rule.markup.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.NativeFacts;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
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
 * Native source identity and resolved tag presence remain independent of rendering capability.
 */
@ParameterizedClass
@EnumSource(Language.class)
class LanguageTaggedListingTest {

    private static final String SOURCE = "source";

    private static final String PYTHON = "python";

    private static final String CONTENT = "print(1)";

    @TempDir
    private Path root;

    private final Language language;

    LanguageTaggedListingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"[source]", "[source,\"\"]", "[source,\" \"]", "[source,language=\" \"]"})
    void rejectsMissingAndBlankTagsWithoutLosingNativeSourceIdentity(String attributes) {
        ParsedDocument document = this.parsed(attributes + "\n----\n" + CONTENT + "\n----");
        Block block = document.document().body().blocks().getFirst();
        assertEquals(Optional.of(SOURCE), document.facts().origin(block).orElseThrow().style());
        assertTrue(block.languageTag().orElse("").isBlank());
        assertEquals(1, new LanguageTaggedListing().findings(document).size());
        assertEquals(block.span(), new LanguageTaggedListing().findings(document).getFirst().span());
    }

    @Test
    void usesNativeResolutionAndPositionalPrecedenceAtEachOccurrence() {
        ParsedDocument document = this.parsed(
            ":tag: python\n\n[source,{tag}]\n----\n" + CONTENT + "\n----\n\n"
                + ":tag:\n\n[source,{tag}]\n----\n" + CONTENT + "\n----\n\n"
                + "[source,python,language=notalanguage]\n----\n" + CONTENT + "\n----\n\n"
                + "[source,language=python]\n----\n" + CONTENT + "\n----"
        );
        assertEquals(
            List.of(Optional.of(PYTHON), Optional.empty(), Optional.of(PYTHON), Optional.of(PYTHON)),
            tags(document)
        );
        assertEquals(
            List.of(Optional.of(SOURCE)), styles(document)
        );
        assertEquals(1, new LanguageTaggedListing().findings(document).size());
        assertEquals(
            document.document().body().blocks().get(1).span(), new LanguageTaggedListing().findings(document).getFirst()
                .span()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"text", "python", "py", "notalanguage"})
    void checksPresenceWithoutCertifyingLanguageMembership(String tag) {
        ParsedDocument document = this.parsed("[source," + tag + "]\n----\n" + CONTENT + "\n----");
        assertEquals(Optional.of(tag), document.document().body().blocks().getFirst().languageTag());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    /*
     * The required document header selects Rouge, so lint never meets the CodeRay adapter in a valid
     * project. A parse that selects CodeRay in its header still reaches the membership the adapter
     * assessed, so the rule keeps reporting a tag that adapter does not support.
     */
    @Test
    void reportsATagTheSelectedCodeRayAdapterDoesNotSupport() {
        ParsedDocument document = this.parsed(
            ":source-highlighter: coderay",
            "[source,notalanguage]\n----\n" + CONTENT + "\n----\n\n[source,python]\n----\n" + CONTENT + "\n----"
        );
        List<Finding> findings = new LanguageTaggedListing().findings(document);
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    MarkupBlockMessage.UNSUPPORTED_LANGUAGE, this.language, "notalanguage", "coderay"
                )
            ),
            findings.stream().map(Finding::message).toList()
        );
        assertEquals(document.document().body().blocks().getFirst().span(), findings.getFirst().span());
    }

    @Test
    void retainsDefaultLanguageAndCloakedLiteralSourceIdentity() {
        ParsedDocument document = this.parsed(
            ":source-language: python\n\n----\n" + CONTENT + "\n----\n\n"
                + "[source]\n....\n" + CONTENT + "\n...."
        );
        assertEquals(2, document.document().body().blocks().size());
        assertEquals(
            List.of(Optional.of(PYTHON), Optional.of(PYTHON)),
            tags(document)
        );
        assertEquals(
            List.of(Optional.of(SOURCE)), styles(document)
        );
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void doesNotInferCodeFromListingDelimitersOrPrintedAttributes() {
        ParsedDocument document = this.parsed(
            "----\n" + CONTENT + "\n----\n\n....\nready\n....\n\n"
                + "[source,asciidoc]\n-----\n[source]\n----\n" + CONTENT + "\n----\n-----"
        );
        assertEquals(3, document.document().body().blocks().size());
        assertEquals(
            List.of(Optional.of("listing"), Optional.of("literal"), Optional.of(SOURCE)),
            document.document().body().blocks().stream().map(
                block -> document.facts().origin(block).orElseThrow().style()
            ).toList()
        );
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    @SneakyThrows
    void retainsEachIncludedOccurrenceAndItsPhysicalContentOwner() {
        Files.writeString(this.root.resolve("code.adoc"), "[source,{tag}]\n----\n" + CONTENT + "\n----\n");
        ParsedDocument document = this.parsed(
            ":tag: python\n\ninclude::code.adoc[]\n\n:tag:\n\ninclude::code.adoc[]"
        );
        List<Block> blocks = document.document().body().blocks();
        assertEquals(2, blocks.size());
        assertEquals(blocks.getFirst().span(), blocks.getLast().span());
        assertEquals(Path.of("code.adoc"), blocks.getLast().span().path());
        assertEquals(3, blocks.getLast().span().startLine());
        assertTrue(
            document.facts().origin(blocks.getFirst()).orElseThrow().position() < document.facts().origin(
                blocks.getLast()
            ).orElseThrow().position()
        );
        assertEquals(1, new LanguageTaggedListing().findings(document).size());
        assertEquals(blocks.getLast().span(), new LanguageTaggedListing().findings(document).getFirst().span());
    }

    @Test
    void retainsNativeSourceStyleAndPhysicalContentWithinAParsedCell() {
        ParsedDocument document = this.parsed(
            "[cols=\"a\"]\n|===\n|[source,python]\n----\n" + CONTENT + "\n----\n|==="
        );
        Block block = document.document().body().blocks().getFirst();
        assertEquals(Optional.of(SOURCE), document.facts().origin(block).orElseThrow().style());
        assertEquals(Optional.of(PYTHON), block.languageTag());
        assertEquals(7, block.span().startLine());
        assertEquals(List.of(CONTENT), block.lines());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void keepsAnEmptyVerbatimBlockWithoutInventingContentOrigin() {
        ParsedDocument document = this.parsed("----\n----");
        Block block = document.document().body().blocks().getFirst();
        assertEquals(List.of(), block.lines());
        assertEquals(Optional.empty(), document.facts().origin(block));
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    @Test
    void neitherInfersCodeIntentFromADrawingOriginNorLosesItsDiagramIdentity() {
        ParsedDocument original = this.parsed("[source]\n----\n" + CONTENT + "\n----");
        Block block = original.document().body().blocks().getFirst();
        NativeFacts facts = original.facts();
        assertFalse(facts.origin(block).orElseThrow().diagram());
        BlockOrigin drawing = new BlockOrigin(
            5, true, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()
        );
        ParsedDocument document = new ParsedDocument(
            original.document(),
            new NativeFacts(
                facts.sourceRecords(), facts.headings(), List.of(new NativeBlock(block, drawing)), facts.structure()
            )
        );
        assertEquals(List.of(block), document.facts().diagrams());
        assertEquals(List.of(), new LanguageTaggedListing().findings(document));
    }

    private static List<Optional<String>> tags(ParsedDocument document) {
        return document.document().body().blocks().stream().map(Block::languageTag).toList();
    }

    private static List<Optional<String>> styles(ParsedDocument document) {
        return document.facts().blocks().stream().map(read -> read.origin().style()).distinct().toList();
    }

    private ParsedDocument parsed(String body) {
        return this.parsed("", body);
    }

    @SneakyThrows
    private ParsedDocument parsed(String header, String body) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Title\n" + (header.isEmpty() ? "" : header + "\n") + "\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), this.language).parsed();
    }
}
