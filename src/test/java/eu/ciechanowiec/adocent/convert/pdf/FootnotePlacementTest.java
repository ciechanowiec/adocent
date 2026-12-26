package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.StagedResources;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Physical destinations and text in actual converted PDFs, including deferred table and box drawing.
 */
class FootnotePlacementTest {

    private static final int TABLE_PADDING = 12;

    private static final int ROW_EXPLANATIONS = 35;

    private static final int FILLER_PARAGRAPHS = 20;

    private static final int CELL_REPETITIONS = 80;

    private static final int DENSE_NOTES = 25;

    private static final int CLEARANCE_NOTES = 160;

    private static final int CONTENTS_SECTIONS = 50;

    private static final int PASS_LIMIT = 32;

    private static final String PASSES = "passes";

    private static final String DESTINATIONS = "destinations";

    private static final String PAGES = "pages";

    private static final String MARKER = "_footnoteref_";

    private static final String NOTE = "_footnotedef_";

    private static final String INITIAL_LAYOUT = "{}";

    private static final String TEXT = "text";

    private static final String PAGE = "page";

    private static final String BASELINE = "y";

    private static final double FOOTER_TOP = 30;

    private static final int LONG_NOTE_REPETITIONS = 600;

    private static final Pattern EXPLANATION = Pattern.compile("explanation\\.");

    private static final String PINNED = """
        = Pinned
        :notitle:

        Opening paragraph.

        == Following section

        Claim.footnote:[Short note.]
        """;

    private static final String SOURCE = """
        = Notes
        :doctype: %s
        :footnotes-title: Document notes

        == First section

        Opening claim.footnote:shared[First note body.]

        [cols="1,1"]
        |===
        |Table claim.footnote:[Table note body.] |Other cell.
        |===

        [.good-example]
        ====
        Example claim.footnote:[Example note body.]
        ====

        <<<

        == Second section

        Repeated claim.footnote:shared[]

        Closing claim.footnote:[Last note body.]
        """;

    @ParameterizedTest
    @ValueSource(strings = {"article", "book"})
    void placesEachOccurrenceBelowItsMarkerAndLinksBothWays(String doctype, @TempDir Path root) {
        JsonNode evidence = rendered(root, SOURCE.formatted(doctype), FootnotePlacement.FLOATING);
        JsonNode destinations = evidence.get(DESTINATIONS);
        for (int number = 1; number <= 5; number++) {
            String marker = MARKER + number;
            String note = NOTE + number;
            JsonNode reference = destinations.get(marker);
            JsonNode definition = destinations.get(note);
            assertEquals(reference.get(PAGE), definition.get(PAGE), evidence.toString());
            assertTrue(reference.get("y").asDouble() > definition.get("y").asDouble(), evidence.toString());
            assertTrue(definition.get("y").asDouble() > FOOTER_TOP, evidence.toString());
            JsonNode page = evidence.get(PAGES).get(reference.get(PAGE).asInt() - 1);
            assertFalse(page.get("notes").isEmpty());
            assertTrue(
                page.get("notes").valueStream().allMatch(noteRun -> noteRun.get("bottom").asDouble() > FOOTER_TOP)
            );
            assertTrue(page.get("links").valueStream().anyMatch(link -> marker.equals(link.get("target").asString())));
            assertTrue(page.get("links").valueStream().anyMatch(link -> note.equals(link.get("target").asString())));
        }
        assertTrue(evidence.get(PASSES).asInt() >= 2, evidence.toString());
        assertFalse(evidence.get(PAGES).toString().contains("Document notes"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"article", "book"})
    void collectsEndNotesAfterBothSections(String doctype, @TempDir Path root) {
        JsonNode evidence = rendered(root, SOURCE.formatted(doctype), FootnotePlacement.END);
        JsonNode destinations = evidence.get(DESTINATIONS);
        int lastMarker = destinations.get("_footnoteref_4").get(PAGE).asInt();
        for (int number = 1; number <= 4; number++) {
            assertTrue(destinations.get(NOTE + number).get(PAGE).asInt() >= lastMarker);
        }
        assertEquals(
            1, evidence.get(PAGES).valueStream().filter(
                page -> page.get(TEXT).asString().contains("Document notes")
            ).count()
        );
    }

    @Test
    void usesOnePassWhenThereAreNoNotes(@TempDir Path root) {
        JsonNode evidence = rendered(root, "= No notes\n\nAn ordinary paragraph.\n", FootnotePlacement.FLOATING);
        assertEquals(1, evidence.get(PASSES).asInt());
        assertTrue(evidence.get(PAGES).toString().contains("An ordinary paragraph."));
    }

    @Test
    void continuesALongNoteAtTheBottomOfSuccessivePages(@TempDir Path root) {
        String source = "= Continued\n\nClaim.footnote:[Opening. " + "A long explanation. ".repeat(
            LONG_NOTE_REPETITIONS
        )
            + "The final words.]\n\nLater body.\n";
        JsonNode evidence = rendered(root, source, FootnotePlacement.FLOATING);
        JsonNode destinations = evidence.get(DESTINATIONS);
        assertEquals(destinations.get("_footnoteref_1").get(PAGE), destinations.get("_footnotedef_1").get(PAGE));
        List<JsonNode> pages = evidence.get(PAGES).valueStream().toList();
        assertTrue(pages.size() > 1, evidence.toString());
        assertTrue(pages.getLast().get(TEXT).asString().contains("The final words."), evidence.toString());
        String complete = pages.stream().map(page -> page.get(TEXT).asString()).collect(Collectors.joining("\n"));
        assertEquals(LONG_NOTE_REPETITIONS, EXPLANATION.matcher(complete).results().count());
        assertTrue(
            pages.stream().skip(1).allMatch(page -> page.get(TEXT).asString().contains("[1] (continued)")),
            evidence.toString()
        );
        assertTrue(
            pages.stream().skip(1).allMatch(
                page -> page.get("links").valueStream()
                    .anyMatch(link -> (MARKER + 1).equals(link.get("target").asString()))
            ),
            evidence.toString()
        );
        assertTrue(
            pages.stream().allMatch(page -> page.get(TEXT).asString().contains("explanation")), evidence.toString()
        );
        assertTrue(
            pages.stream().allMatch(
                page -> page.get("runs").valueStream()
                    .filter(run -> run.get(TEXT).asString().contains("explanation"))
                    .allMatch(run -> run.get("y").asDouble() > FOOTER_TOP)
            ),
            evidence.toString()
        );
    }

    @Test
    void retainsTheWholeCellWhenItsNoteContinues(@TempDir Path root) {
        String source = "= Cell\n\n[cols=\"a\"]\n|===\n|Claim.footnote:[Opening. "
            + "Explanation. ".repeat(LONG_NOTE_REPETITIONS)
            + "Last words.]\n\nRetained middle paragraph.\n\nRetained final paragraph.\n|===\n";
        JsonNode evidence = rendered(root, source, FootnotePlacement.FLOATING);
        String text = evidence.get(PAGES).toString();
        assertTrue(text.contains("Retained middle paragraph."), text);
        assertTrue(text.contains("Retained final paragraph."), text);
        JsonNode destinations = evidence.get(DESTINATIONS);
        assertTrue(destinations.has(MARKER + 1), destinations.toString());
        assertEquals(destinations.get(MARKER + 1).get(PAGE), destinations.get(NOTE + 1).get(PAGE));
    }

    @Test
    void startsBothLongNotesWithTheirMarkersAndContinuesWithoutSkippingPages(@TempDir Path root) {
        String source = "= Two\n\nClaim.footnote:[First. " + "Alpha detail. ".repeat(LONG_NOTE_REPETITIONS)
            + "First ending.] Other claim.footnote:[Second. " + "Beta detail. ".repeat(LONG_NOTE_REPETITIONS)
            + "Second ending.]\n";
        JsonNode evidence = rendered(root, source, FootnotePlacement.FLOATING);
        assertMarkerPages(evidence, 2);
        List<JsonNode> pages = evidence.get(PAGES).valueStream().toList();
        String complete = pages.stream().map(page -> page.get(TEXT).asString()).collect(Collectors.joining("\n"));
        for (String token : List.of("Alpha", "Beta")) {
            assertEquals(LONG_NOTE_REPETITIONS, Pattern.compile(token).matcher(complete).results().count());
            List<Integer> carrying = IntStream.range(0, pages.size())
                .filter(number -> pages.get(number).get(TEXT).asString().contains(token)).boxed().toList();
            assertEquals(IntStream.rangeClosed(0, carrying.getLast()).boxed().toList(), carrying);
        }
    }

    @Test
    void keepsNestedDocumentCellMarkersWithTheirNotesAfterReflow(@TempDir Path root) {
        String source = "= Cells\n\n" + "A paragraph taking some room on the page.\n\n".repeat(FILLER_PARAGRAPHS)
            + "[cols=\"a\"]\n|===\n|A cell claim.footnote:[" + "Cell explanation. ".repeat(CELL_REPETITIONS)
            + "]\n\nAnother cell paragraph.\n|===\n\n"
            + "[.good-example]\n====\n* Box claim.footnote:[Box explanation.]\n====\n";
        JsonNode evidence = rendered(root, source, FootnotePlacement.FLOATING);
        JsonNode destinations = evidence.get(DESTINATIONS);
        for (int number = 1; number <= 2; number++) {
            assertEquals(
                destinations.get(MARKER + number).get(PAGE),
                destinations.get(NOTE + number).get(PAGE), evidence.toString()
            );
        }
    }

    @Test
    void paginatesRowsAgainstEachPagesFootnoteArea(@TempDir Path root) {
        String rows = IntStream.rangeClosed(1, DENSE_NOTES).mapToObj(
            number -> "|ROW " + number + " claim.footnote:[Note " + number + ". "
                + "Explanation. ".repeat(ROW_EXPLANATIONS) + "Ending%d.]%n".formatted(number)
        ).collect(Collectors.joining());
        String source = "= Tables\n\n" + "Padding paragraph.\n\n".repeat(TABLE_PADDING)
            + "[cols=\"1\"]\n|===\n" + rows + "|===\n";
        JsonNode evidence = rendered(root, source, FootnotePlacement.FLOATING);
        assertTrue(evidence.get(PASSES).asInt() < PASS_LIMIT, evidence.toString());
        assertMarkerPages(evidence, DENSE_NOTES);
        assertTrue(
            IntStream.rangeClosed(1, DENSE_NOTES).allMatch(
                number -> evidence.get(PAGES).get(evidence.get(DESTINATIONS).get(NOTE + number).get(PAGE).asInt() - 1)
                    .get(TEXT).asString().contains("Ending%d.".formatted(number))
            ),
            evidence.toString()
        );
        assertTrue(
            evidence.get(PAGES).valueStream().allMatch(
                page -> page.get("runs").valueStream()
                    .filter(run -> run.get(TEXT).asString().startsWith("ROW"))
                    .allMatch(
                        run -> run.get("y").asDouble() > page.get("notes").valueStream()
                            .mapToDouble(note -> note.get("top").asDouble()).max().orElse(0)
                    )
            ),
            evidence.toString()
        );
    }

    @Test
    void stabilizesDenseNotesWithTheSamePassCountOnRepeatedConversions(@TempDir Path root) {
        String source = "= Dense\n\n" + ("Claim.footnote:[" + "An explanation. ".repeat(10) + "]\n\n").repeat(
            DENSE_NOTES
        );
        JsonNode first = rendered(root.resolve("first"), source, FootnotePlacement.FLOATING);
        JsonNode second = rendered(root.resolve("second"), source, FootnotePlacement.FLOATING);
        assertEquals(first.get(PASSES), second.get(PASSES));
        assertEquals(first.get(DESTINATIONS), second.get(DESTINATIONS));
        assertTrue(first.get(PASSES).asInt() < PASS_LIMIT, first.toString());
        for (int number = 1; number <= DENSE_NOTES; number++) {
            JsonNode destinations = first.get(DESTINATIONS);
            assertEquals(
                destinations.get(MARKER + number).get(PAGE),
                destinations.get(NOTE + number).get(PAGE)
            );
        }
    }

    @Test
    @SneakyThrows
    void reservesMarkerClearanceForTheLastItemsOfLists(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String source = Files.readString(workspace.carried("footnote-clearance.adoc").value());
        JsonNode result = rendered(root, source, FootnotePlacement.FLOATING);
        assertMarkerPages(result, CLEARANCE_NOTES);
        assertTrue(result.get(PASSES).asInt() < PASS_LIMIT, result.toString());
    }

    /*
     * Each opening is a heading pair and a noted paragraph near a page bottom. Its height there
     * exceeds its height at a page top, where the heading space collapses, by just enough to
     * reverse the admission each time. The first opening moves the second, so their flips never
     * pause together: judged by the latest landing alone, this layout cycles until the bound.
     */
    @Test
    @SneakyThrows
    void settlesOpeningsWhoseHeightDependsOnWhereTheyLand(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String source = Files.readString(workspace.carried("footnote-openings.adoc").value());
        JsonNode result = rendered(root, source, FootnotePlacement.FLOATING);
        assertTrue(result.get(PASSES).asInt() < PASS_LIMIT, result.toString());
        assertMarkerPages(result, 2);
        String text = result.get(PAGES).valueStream().map(page -> page.get(TEXT).asString())
            .collect(Collectors.joining("\n"));
        for (String heading : List.of("Scenario A", "Context A", "Steps A", "Scenario B", "Context B", "Steps B")) {
            assertEquals(1, Pattern.compile(heading).matcher(text).results().count(), text);
        }
    }

    @Test
    void startsTheBodyBelowContentsEndingOnAFootnotePage(@TempDir Path root) {
        String sections = IntStream.rangeClosed(1, CONTENTS_SECTIONS).mapToObj(
            number -> "== Section " + number + "\n\nClaim " + number + ".footnote:[Note " + number + ".]\n\n"
        ).collect(Collectors.joining());
        JsonNode result = rendered(root, "= Contents\n:toc:\n\n" + sections, FootnotePlacement.FLOATING);
        JsonNode page = result.get(PAGES).valueStream()
            .filter(candidate -> candidate.get(TEXT).asString().contains("Claim 1.")).findFirst().orElseThrow();
        List<JsonNode> lines = page.get("lines").valueStream().toList();
        double contents = lines.stream()
            .filter(line -> line.get(TEXT).asString().replace(" ", "").contains(".."))
            .mapToDouble(line -> line.get(BASELINE).asDouble()).min().orElseThrow();
        double heading = lines.stream()
            .filter(line -> "Section1".equals(line.get(TEXT).asString().replace(" ", "")))
            .mapToDouble(line -> line.get(BASELINE).asDouble()).max().orElseThrow();
        assertTrue(heading < contents, page.toString());
        assertMarkerPages(result, CONTENTS_SECTIONS);
    }

    @Test
    void compactsEmptyPagesLeftByEarlierPagePins(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written("= Pinned\n:notitle:\n\nClaim.footnote:[Short note.]\n");
        PdfPasses.rendered(manifest -> pinnedPass(workspace, input, manifest, "{\"pins\":{\"unit-2\":5}}"));
        JsonNode result = evidence(workspace);
        assertEquals(1, result.get(PAGES).size(), result.toString());
        assertMarkerPages(result, 1);
        assertTrue(result.get(PASSES).asInt() >= 2, result.toString());
    }

    @ParameterizedTest
    @ValueSource(ints = {18, 20, 22})
    void keepsAHeadingWithItsFirstParagraphAndNote(int padding, @TempDir Path root) {
        String source = "= Headings\n\n" + "Padding paragraph.\n\n".repeat(padding)
            + "== Following section\n\nClaim.footnote:[" + "An explanation. ".repeat(ROW_EXPLANATIONS) + "]\n";
        JsonNode result = rendered(root, source, FootnotePlacement.FLOATING);
        int page = result.get(DESTINATIONS).get(MARKER + 1).get(PAGE).asInt();
        assertTrue(
            result.get(PAGES).get(page - 1).get(TEXT).asString().contains("Following section"), result.toString()
        );
        assertMarkerPages(result, 1);
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 22, 24, 26})
    void keepsAHeadingWithTheOpeningTableOnFootnotePages(int padding, @TempDir Path root) {
        String source = "= Heading and table\n\nOpening.footnote:[A short note.]\n\n"
            + "Padding paragraph.\n\n".repeat(padding)
            + "== Following table\n\n[%header,cols=\"1\"]\n|===\n|Heading\n|First row.\n|Last row.\n|===\n";
        JsonNode result = rendered(root, source, FootnotePlacement.FLOATING);
        JsonNode headingPage = result.get(PAGES).valueStream()
            .filter(page -> page.get(TEXT).asString().contains("Following table")).findFirst().orElseThrow();
        assertTrue(headingPage.get(TEXT).asString().contains("First row."), result.toString());
    }

    @Test
    void releasesPagePinsWhenTheHeadingParagraphAndNoteFitTogether(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(PINNED);
        PdfPasses.rendered(manifest -> pinnedPass(workspace, input, manifest, "{\"pins\":{\"unit-5\":2}}"));
        JsonNode result = evidence(workspace);
        assertEquals(1, result.get(PAGES).size(), result.toString());
        assertTrue(result.get(PAGES).get(0).get(TEXT).asString().contains("Following section"));
        assertMarkerPages(result, 1);
    }

    @SneakyThrows
    private static void pinnedPass(ConvertWorkspace workspace, SafePath input, Path manifest, String initial) {
        if (INITIAL_LAYOUT.equals(Files.readString(manifest))) {
            Files.writeString(manifest, initial);
        }
        ConversionResources resources = workspace.resources();
        Options options = Options.builder().backend("pdf").safe(SafeMode.UNSAFE).standalone(true)
            .baseDir(workspace.root().toFile()).toFile(workspace.root().resolve("notes.pdf").toFile())
            .attributes(
                Attributes.builder()
                    .attribute("adocent-footnotes", "floating")
                    .attribute("adocent-footnote-layout", manifest.toString())
                    .attribute("pdf-theme", resources.theme().toString())
                    .attribute("pdf-fontsdir", StagedResources.fonts() + ",GEM_FONTS_DIR")
                    .build()
            ).build();
        StyledEngine.engine().rendered(input.value().toFile(), options);
    }

    private static void assertMarkerPages(JsonNode evidence, int count) {
        JsonNode destinations = evidence.get(DESTINATIONS);
        for (int number = 1; number <= count; number++) {
            assertEquals(destinations.get(MARKER + number).get(PAGE), destinations.get(NOTE + number).get(PAGE));
        }
    }

    private static JsonNode rendered(Path root, CharSequence source, FootnotePlacement placement) {
        return new FootnoteEvidence(root).rendered(source, placement);
    }

    private static JsonNode evidence(ConvertWorkspace workspace) {
        return new FootnoteEvidence(workspace.root()).read();
    }
}
