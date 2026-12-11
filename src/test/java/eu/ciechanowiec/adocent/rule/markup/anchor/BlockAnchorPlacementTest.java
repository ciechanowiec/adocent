package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BlockAnchor;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class BlockAnchorPlacementTest {

    private static final String ANCHOR = "[[access-map]]";

    private static final String LINE_BREAK = "\n";

    private static final String TABLE = "[cols=\"1,1\"]\n|===\n|Role |Access\n|===";

    private static final String IMAGE = "image::map.svg[Access map]";

    private static final String DRAWING = "....\n+---+     +---+\n| A |---->| B |\n+---+     +---+\n....";

    @TempDir
    private Path root;

    private final Language language;

    BlockAnchorPlacementTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {TABLE, IMAGE, DRAWING})
    void acceptsTheNativeTableOrFigureAnchorThroughAttachedMetadata(String block) {
        ParsedDocument parsed = this.parsed(ANCHOR + "\n.Access map\n[role=example]\n" + block);
        assertEquals(List.of(new BlockAnchor("access-map", 3)), parsed.facts().structure().anchors());
        assertEquals(List.of(), new AnchorFormat().findings(parsed));
    }

    @ParameterizedTest
    @ValueSource(strings = {".Access map\n", "[role=example]\n.Access map\n", ""})
    void permitsAnAnchorInsideItsContiguousMetadata(String before) {
        assertEquals(List.of(), new AnchorFormat().findings(this.parsed(before + ANCHOR + LINE_BREAK + TABLE)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "....\nordinary output\n....", "[source,java]\n----\nclass Example {}\n----",
            "----\nordinary output\n----", "....\nOpis wyniku\n...."
        }
    )
    void acceptsTitledVerbatimBlocksWithoutDeclaringThemDiagrams(String block) {
        ParsedDocument parsed = this.parsed(ANCHOR + "\n.Access map\n" + block);
        assertEquals(List.of(new BlockAnchor("access-map", 3)), parsed.facts().structure().anchors());
        assertEquals(List.of(), new AnchorFormat().findings(parsed));
        assertEquals(List.of(), parsed.facts().diagrams());
    }

    @Test
    void retainsStandaloneAnchorsOnUntitledRecognizedDrawings() {
        ParsedDocument parsed = this.parsed(ANCHOR + LINE_BREAK + DRAWING);
        assertEquals(List.of(new BlockAnchor("access-map", 3)), parsed.facts().structure().anchors());
        assertEquals(List.of(), new AnchorFormat().findings(parsed));
        assertEquals(1, parsed.facts().diagrams().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void requiresANonblankTitleForOrdinaryOutput(String title) {
        String body = ANCHOR + "\n[title=\"" + title + "\"]\n....\nordinary output\n....";
        assertEquals(1, new AnchorFormat().findings(this.parsed(body)).size());
    }

    @Test
    void acceptsACellOwnedTitledLiteralBlock() {
        String body = "[cols=\"a\"]\n|===\na|\n" + ANCHOR + "\n.Output\n....\nplain output\n....\n|===";
        ParsedDocument parsed = this.parsed(body);
        assertEquals(List.of(), new AnchorFormat().findings(parsed));
        assertEquals(List.of(new BlockAnchor("access-map", 6)), parsed.facts().structure().anchors());
    }

    @ParameterizedTest
    @ValueSource(strings = {"....\noutput\n....", "[source,text]\n----\noutput\n----"})
    void preservesTheRenderedAnchorAndReferenceOnTitledVerbatimBlocks(String block) {
        String body = ANCHOR + "\n.Output\n" + block + "\n\nSee xref:#access-map[the output].";
        assertEquals(List.of(), new AnchorFormat().findings(this.parsed(body)));
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            String html = engine.convert(body, Options.builder().safe(SafeMode.SECURE).standalone(false).build());
            assertTrue(html.contains("id=\"access-map\""), html);
            assertTrue(html.contains("href=\"#access-map\">the output</a>"), html);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {LINE_BREAK, "// A comment\n", "Unrelated prose.\n\n"})
    void rejectsSeparatedMetadataEvenForATitledVerbatimBlock(String gap) {
        String body = ANCHOR + LINE_BREAK + gap + ".Output\n....\nordinary output\n....";
        assertEquals(1, new AnchorFormat().findings(this.parsed(body)).size());
    }

    @Test
    void preservesDisplayedAnchorSyntaxInsideATitledListing() {
        String body = """
            .Source example
            [source,asciidoc]
            ------
            [[displayed-anchor]]
            .Displayed title
            ....
            ordinary output
            ....
            ------""";
        assertEquals(List.of(), new AnchorFormat().findings(this.parsed(body)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A paragraph.", ". A list item.", "====\nAn example.\n====", "----\nordinary output\n----",
            "....\nordinary output\n....", "____\nQuoted prose.\n____"
        }
    )
    void keepsOtherBlockKindsOutsideTheStandalonePermission(String block) {
        assertEquals(1, new AnchorFormat().findings(this.parsed(ANCHOR + LINE_BREAK + block)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {LINE_BREAK, "// A comment\n", "Unrelated prose.\n\n"})
    void rejectsNonmetadataBetweenTheAnchorAndTheBlock(String gap) {
        assertEquals(1, new AnchorFormat().findings(this.parsed(ANCHOR + LINE_BREAK + gap + TABLE)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[Access_Map]]", "[[access-map,Label]]", "[#access-map]"})
    void preservesCanonicalSyntaxAndLabelRestrictions(String anchor) {
        assertFalse(new AnchorFormat().findings(this.parsed(anchor + LINE_BREAK + TABLE)).isEmpty());
    }

    @Test
    @SneakyThrows
    void keepsIncludedDeclarationsAndTheirDiagnosticLocations() {
        Path included = this.root.resolve("table.adoc");
        Files.writeString(included, ANCHOR + "\n.Access map\n" + TABLE);
        String text = "include::table.adoc[]\n\nSee xref:#access-map[the access table].";
        ParsedDocument accepted = this.parsed(text);
        assertEquals(List.of(), new AnchorFormat().findings(accepted));
        assertEquals(List.of(), new XrefTargets().findings(accepted));
        Files.writeString(included, ANCHOR + "\n\n" + TABLE);
        ParsedDocument changed = this.parsed(text);
        assertEquals(1, new AnchorFormat().findings(changed).size());
        assertEquals(Path.of("table.adoc"), new AnchorFormat().findings(changed).getFirst().span().path());
        assertEquals(1, new AnchorFormat().findings(changed).getFirst().span().startLine());
        Files.writeString(included, ANCHOR + "\n.Access map\n" + TABLE);
        assertEquals(List.of(), new AnchorFormat().findings(this.parsed(text)));
    }

    @Test
    void bindsTheRenderedIdentifierToTheTableAndTheReferenceToThatIdentifier() {
        String text = ANCHOR + "\n.Access map\n" + TABLE + "\n\nSee xref:#access-map[the access table].";
        assertEquals(List.of(), new AnchorFormat().findings(this.parsed(text)));
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            String html = engine.convert(text, Options.builder().safe(SafeMode.SECURE).standalone(false).build());
            assertTrue(html.contains("<table id=\"access-map\""), html);
            assertTrue(html.contains("href=\"#access-map\">the access table</a>"), html);
        }
    }

    @SneakyThrows
    private ParsedDocument parsed(String prose) {
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + prose + LINE_BREAK);
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
