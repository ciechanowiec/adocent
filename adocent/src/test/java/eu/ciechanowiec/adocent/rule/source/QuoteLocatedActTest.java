package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.extraction.ReadText;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorFault;
import eu.ciechanowiec.adocent.rule.source.quote.ActQuoteLocation;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteEvidence;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteLocation;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognizedText;
import eu.ciechanowiec.adocent.rule.source.section.HeadedDocument;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * English and Polish citations receive the same checked act scopes in every supported archive format.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteLocatedActTest {

    private static final String PDF = "pdf";

    private static final String DOCX = "docx";

    private static final String HTML = "html";

    private static final String POLISH = "Polish legal act";

    private static final String EUROPEAN = "European Union legal act";

    private static final String FIRST = "The board represents the company.";

    private static final String SECOND = "The director signs.";

    private static final ActArchive ACT = new ActArchive(
        List.of(
            List.of("Act", "Art. 21^2^. § 1. " + FIRST),
            List.of(
                "Continued on another page.", "§ 2. " + SECOND,
                "Art. 212. § 1. Other provision.", "§ 2. " + FIRST
            )
        )
    );

    private final Language language;

    QuoteLocatedActTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {PDF, DOCX, HTML, "htm", "xhtml"})
    void checksTheSameActUnitsInEachSupportedFormat(String suffix, @TempDir Path root) {
        String path = archive(root, suffix, ACT.bytes(suffix));
        for (String type : List.of(POLISH, EUROPEAN)) {
            this.assertArticleType(root, path, type);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PDF, DOCX, HTML, "htm", "xhtml"})
    void verifiesParagraphRootsWithoutTreatingTheirSubunitsAsRoots(String suffix, @TempDir Path root) {
        ActArchive regulation = new ActArchive(
            List.of(
                List.of("Regulation", "§ 1. 1. " + FIRST, "1) The first point."),
                List.of("The same point continues.", "§ 1^1^. " + SECOND, "§ 2. " + FIRST, "§ 11. Other wording.")
            )
        );
        String path = archive(root, suffix, regulation.bytes(suffix));
        for (String type : List.of(POLISH, EUROPEAN)) {
            this.assertParagraphType(root, path, type);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PDF, DOCX, HTML})
    void distinguishesArticleBasedSourcesFromAmbiguousMixedRoots(String suffix, @TempDir Path root) {
        String articlePath = archive(root, suffix, ACT.bytes(suffix));
        assertTrue(
            this.faults(root, articlePath, new Citation(POLISH, "§ 1", FIRST)).getFirst()
                .contains("begin with 'art.'")
        );
        ActArchive mixed = new ActArchive(
            List.of(
                List.of(
                    "§ 1. The amendment reads:", "Art. 1. " + FIRST, "§ 2. The regulation continues."
                )
            )
        );
        String mixedPath = archive(root, suffix, mixed.bytes(suffix));
        for (String locator : List.of("§ 1", "art. 1", "§ 2")) {
            this.assertMixedRoot(root, mixedPath, locator);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PDF, DOCX, HTML})
    void rejectsDuplicateParagraphRootsInEveryArchiveFormat(String suffix, @TempDir Path root) {
        ActArchive duplicate = new ActArchive(List.of(List.of("§ 1. Old wording.", "§ 1. " + FIRST)));
        String path = archive(root, suffix, duplicate.bytes(suffix));
        assertTrue(this.faults(root, path, new Citation(POLISH, "§ 1", FIRST)).getFirst().contains("ambiguous"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"", "page 1", "art.210", "art. 21^2^ §1", "art. 21^2^ nonsense § 1",
            "art. 21^2^ § 1 k.s.h.", "§ 1 art. 21^2^", "art. 21^2^ § 1 § 2"}
    )
    void reportsMissingMalformedAndNonUnitLocators(String locator, @TempDir Path root) {
        String path = archive(root, HTML, ACT.bytes(HTML));
        List<String> found = this.faults(root, path, new Citation(POLISH, locator, FIRST));
        assertEquals(1, found.size());
        assertTrue(found.getFirst().contains("write a complete statutory unit locator"));
    }

    @ParameterizedTest
    @ValueSource(strings = {PDF, DOCX, HTML})
    void reportsDuplicateArticleHeadingsAndMissingSourceStructure(String suffix, @TempDir Path root) {
        ActArchive ambiguous = new ActArchive(
            List.of(
                List.of(
                    "Art. 1. Quoted amendment.", "Art. 1. " + FIRST
                )
            )
        );
        String path = archive(root, suffix, ambiguous.bytes(suffix));
        assertTrue(this.faults(root, path, new Citation(POLISH, "art. 1", FIRST)).getFirst().contains("ambiguous"));
        ActArchive unstructured = new ActArchive(List.of(List.of(FIRST)));
        String without = archive(root, suffix, unstructured.bytes(suffix));
        assertTrue(
            this.faults(root, without, new Citation(EUROPEAN, "art. 1", FIRST)).getFirst().contains(
                "no reliable heading"
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {PDF, DOCX, HTML})
    void readsSeparateMarkerLinesAndAdjacentNativeSuperscriptRuns(String suffix, @TempDir Path root) {
        ActArchive archive = new ActArchive(
            List.of(
                List.of(
                    "Art. 300^9^^7^. 1.", "1)", FIRST, "2)", SECOND
                )
            )
        );
        String path = archive(root, suffix, archive.bytes(suffix));
        assertEquals(List.of(), this.faults(root, path, new Citation(POLISH, "art. 300^97^ ust. 1 pkt 1", FIRST)));
        assertEquals(1, this.faults(root, path, new Citation(POLISH, "art. 300^97^ ust. 1 pkt 2", FIRST)).size());
    }

    @Test
    void keepsDocxNotesOutsideTheBodyOfTheLastArticle(@TempDir Path root) {
        HeadedDocument document = new HeadedDocument(List.of(Map.entry("p", "Art. 1. Body wording.")), FIRST);
        String path = archive(root, DOCX, document.word());
        assertTrue(
            this.faults(root, path, new Citation(POLISH, "art. 1", FIRST)).getFirst().contains("no established unit")
        );
    }

    @Test
    void reportsAnUnsupportedActArchiveAndLeavesOrdinarySourceLocatorsIntact(@TempDir Path root) {
        String path = archive(root, "txt", ("Art. 1. " + FIRST).getBytes(StandardCharsets.UTF_8));
        assertTrue(
            this.faults(root, path, new Citation(POLISH, "art. 1", FIRST)).getFirst().contains("unit locations require")
        );
        assertEquals(List.of(), this.faults(root, path, new Citation("Report", "line 1", FIRST)));
        String pdf = archive(root, PDF, ACT.bytes(PDF));
        assertEquals(List.of(), this.faults(root, pdf, new Citation("Report", "page 1", FIRST)));
        assertEquals(List.of(), this.faults(root, pdf, new Citation("Legal source", "page 1", FIRST)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"art. 212", "§ 212"})
    void refusesOcrGeometryEvenWhenRecognizedTextContainsTheQuote(String locator) {
        CitedItem item = new CitedItem("<<act>>, " + locator + ": \"+" + FIRST + "+\"", 0);
        ActQuoteLocation location = new ActQuoteLocation(new QuoteLocation(item, "act.pdf", Path.of("act.pdf")));
        Optional<LocatorFault> fault = location.fault(
            Optional.empty(),
            ReadText.recognized(Optional.of(RecognizedText.kept("Art. 212. " + FIRST))), FIRST
        );
        assertTrue(fault.orElseThrow().message().in(Language.ENGLISH).contains("optical recognition"));
    }

    @Test
    void reportsAnArchiveReadingThatSuppliesNoStructuredBody() {
        CitedItem item = new CitedItem("<<act>>, art. 1: \"+" + FIRST + "+\"", 0);
        ActQuoteLocation location = new ActQuoteLocation(new QuoteLocation(item, "act.docx", Path.of("act.docx")));
        Optional<LocatorFault> fault = location.fault(Optional.empty(), ReadText.read(Optional.of(FIRST)), FIRST);
        assertTrue(fault.orElseThrow().message().in(Language.ENGLISH).contains("no readable act body"));
    }

    @Test
    void preservesMissingQuoteOutcomesAndTheLocatorSourceSpan(@TempDir Path root) {
        String path = archive(root, HTML, ACT.bytes(HTML));
        List<QuoteCheck> missing = this.checks(root, path, new Citation(POLISH, "art. 212", "Absent wording."));
        assertEquals(List.of(QuoteOutcome.MISSING), missing.stream().map(QuoteCheck::outcome).toList());
        assertEquals(Optional.empty(), missing.getFirst().fault());
        QuoteCheck misplaced = this.checks(root, path, new Citation(POLISH, "art. 212 § 1", FIRST)).getFirst();
        LocatorFault fault = misplaced.fault().orElseThrow();
        assertEquals(misplaced.item().locatorOffset().orElseThrow(), fault.offset());
        assertEquals("art. 212 § 1".length(), fault.length());
    }

    private List<String> faults(Path root, String path, Citation citation) {
        return this.checks(root, path, citation).stream()
            .flatMap(check -> check.fault().stream()).map(fault -> fault.message().in(Language.ENGLISH)).toList();
    }

    private List<QuoteCheck> checks(Path root, String path, Citation citation) {
        String locator = citation.locator().isEmpty() ? "" : ", " + citation.locator();
        SourceReading reading = new SourceWorkspace(root, this.language).reading(
            """
                = Notes

                A provision applies.footnote:[<<act>>%s: "+%s+".]

                [[sources]]
                == Sources

                . [[act,Act]]_Act_
                [horizontal.source-fields]
                Type:: %s
                Archived as:: `%s`
                """.formatted(locator, citation.quote(), citation.type(), path)
        );
        return new QuoteEvidence(reading).checks();
    }

    private static String archive(Path root, String suffix, byte[] bytes) {
        return QuoteLocatedPdfTest.archived(root, "act." + suffix, bytes);
    }

    private void assertArticleType(Path root, String path, String type) {
        assertEquals(List.of(), this.faults(root, path, new Citation(type, "art. 21^2^ § 1", FIRST)));
        assertEquals(
            List.of(), this.faults(
                root, path, new Citation(type, "art. 21^2^", FIRST + " Continued on another page.")
            )
        );
        assertEquals(List.of(), this.faults(root, path, new Citation(type, "art. 21^2^-212 § 2", FIRST)));
        assertEquals(
            List.of(
                "The quote is not in art. 21^2^ § 2 of \"" + path
                    + "\", but in art. 21^2^ § 1 and art. 212 § 2"
            ),
            this.faults(root, path, new Citation(type, "art. 21^2^ § 2", FIRST))
        );
        assertEquals(1, this.faults(root, path, new Citation(type, "art. 212 § 1", FIRST)).size());
        assertEquals(
            1, this.faults(
                root, path, new Citation(type, "art. 21^2^ § 1", "Continued on another page. § 2. " + SECOND)
            ).size()
        );
    }

    private void assertParagraphType(Path root, String path, String type) {
        assertEquals(List.of(), this.faults(root, path, new Citation(type, "§ 1", FIRST)));
        assertEquals(
            List.of(), this.faults(
                root, path, new Citation(
                    type, "§ 1 ust. 1 pkt 1",
                    "The first point. The same point continues."
                )
            )
        );
        assertEquals(List.of(), this.faults(root, path, new Citation(type, "§ 1-2", SECOND)));
        assertEquals(List.of(), this.faults(root, path, new Citation(type, "§ 1 i 2", FIRST)));
        assertEquals(List.of(), this.faults(root, path, new Citation(type, "§ 1^1^", SECOND)));
        assertTrue(
            this.faults(root, path, new Citation(type, "§ 11", SECOND)).getFirst().contains("but in § 1^1^")
        );
        assertTrue(
            this.faults(root, path, new Citation(type, "ust. 1", FIRST)).getFirst().contains("begin with '§'")
        );
        assertTrue(
            this.faults(root, path, new Citation(type, "art. 1", FIRST)).getFirst().contains("begin with '§'")
        );
    }

    private void assertMixedRoot(Path root, String mixedPath, String locator) {
        assertTrue(
            this.faults(root, mixedPath, new Citation(POLISH, locator, FIRST)).getFirst()
                .contains("unambiguous explicit outer")
        );
    }

    private record Citation(String type, String locator, String quote) {
    }
}
