package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.SourcesSection;
import eu.ciechanowiec.adocent.facts.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.facts.CitationEntryMessage;
import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.FindingWording;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.rule.NativeRecords;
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
 * What the bibliography anchor marks, and what two entries carrying one label render as.
 *
 * <p>The failing fixture of the rule writes a bibliography whose anchor does mark a heading, because
 * a document whose anchor marks nothing has no bibliography for the rest of the fixture to be about.
 * The anchor that marks nothing and the anchor separated from what it marks are therefore written
 * here, and so are the two entries that render as one source under two numbers.
 */
@ParameterizedClass
@EnumSource(Language.class)
class BibliographyFormatTest {

    private static final int UNOWNED_REQUEST = 11;

    private static final int UNOWNED_BY = 12;

    private static final String INCLUDED = "included.adoc";

    private static final String SECTION = "[[sources]]\n== Sources\n\n";

    private static final String ENTRY = """
        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Title:: Record
        Request of:: 20 September 2026
        By:: email
        """;

    private final Language language;

    private final String unmarked;

    BibliographyFormatTest(Language language) {
        this.language = language;
        this.unmarked = WordingCatalog.carried().formatted(
            CitationBibliographyMessage.UNMARKED_SECTION, language, WordingCatalog.carried().text(
                MarkerWording.SOURCES, language
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "An entry may open with a `+[[[id]]]+` anchor in that syntax.|0",
            "An entry may open with a `[[[id]]]` anchor in that syntax.|1",
            "* [[[smith]]] Smith, A Book About Things.|1"
        }
    )
    @SneakyThrows
    void refusesOnlyATripleAnchorThatPassthroughDoesNotProtect(String written, long expected, @TempDir Path root) {
        List<Finding> findings = CitationWorkspace.bibliography(this.language).findings(
            new CitationWorkspace(root, this.language).parsed(CitationWorkspace.around(written))
        );
        assertEquals(
            expected, findings.stream().filter(
                finding -> finding.message().equals(
                    this.said(CitationBibliographyMessage.NATIVE_BIBLIOGRAPHY, SourcesSection.ANCHOR)
                )
            ).count()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[[Sources]]", "[[sources,]]", "[[sources]"})
    @SneakyThrows
    void rejectsMissingAndMalformedSectionMarkersWithoutLosingIncludedEntries(String marker, @TempDir Path root) {
        Path included = root.resolve(INCLUDED);
        String original = SECTION + ENTRY;
        CitationWorkspace workspace = CitationWorkspace.including(root, this.language, INCLUDED, original);
        String text = CitationWorkspace.around("== Topic\n\nOrdinary prose.\n\ninclude::included.adoc[]");
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(text)));
        Files.writeString(included, new NativeRecords(this.language).text(original.replace("[[sources]]", marker)));
        ParsedDocument changed = workspace.parsed(text);
        assertFinding(
            CitationWorkspace.bibliography(this.language).findings(changed), INCLUDED, marker.isEmpty() ? 2 : 1,
            this.unmarked
        );
        assertEquals(
            List.of("record"), changed.document().markup().bibliography().stream().map(entry -> entry.anchor().id())
                .toList()
        );
        Files.writeString(included, new NativeRecords(this.language).text(original));
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(text)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[sources]]", ""})
    @SneakyThrows
    void retainsAHeadlessIncludedRecordForItsStructuralFinding(String marker, @TempDir Path root) {
        Path included = root.resolve(INCLUDED);
        String original = SECTION + ENTRY;
        CitationWorkspace workspace = CitationWorkspace.including(root, this.language, INCLUDED, original);
        String text = CitationWorkspace.around("== Topic\n\nOrdinary prose.\n\ninclude::included.adoc[]");
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(text)));
        Files.writeString(included, new NativeRecords(this.language).text(marker + "\n\n\n" + ENTRY));
        ParsedDocument changed = workspace.parsed(text);
        assertFinding(
            CitationWorkspace.bibliography(this.language).findings(changed), INCLUDED, marker.isEmpty() ? 4 : 1,
            marker.isEmpty() ? this.unmarked : this.said(CitationBibliographyMessage.HEADLESS_ANCHOR)
        );
        assertEquals(1, changed.document().markup().bibliography().size());
        Files.writeString(included, new NativeRecords(this.language).text(original));
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(text)));
    }

    @Test
    void reportsLaterHeadingsWithoutAdoptingThemForAHeadlessRecord(@TempDir Path root) {
        assertEquals(
            List.of(
                this.said(CitationBibliographyMessage.HEADLESS_ANCHOR), this.said(
                    CitationBibliographyMessage.TRAILING_SECTION
                )
            ),
            raised(root, "[[sources]]\n\n" + ENTRY + "\n== Later\n")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {". [[[record", ". [[record"})
    void usesExplicitNativeRecordsWithoutInventingMalformedDeclarations(String header, @TempDir Path root) {
        String valid = SECTION + ENTRY;
        assertEquals(List.of(), raised(root, valid));
        String changed = valid.replace(". [[record,Record]]_Record_", header);
        String message = header.contains("[[[") ? this.said(CitationBibliographyMessage.RECORD_ITEM)
            : this.said(CitationEntryMessage.ENTRY_ANCHOR);
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(CitationWorkspace.around(changed));
        List<Finding> findings = CitationWorkspace.bibliography(this.language).findings(document);
        assertEquals(
            List.of(8),
            findings.stream().map(finding -> finding.span().startLine()).toList()
        );
        assertEquals(List.of(message), findings.stream().map(Finding::message).distinct().toList());
        assertEquals(
            List.of(Path.of("sources.adoc")), findings.stream().map(finding -> finding.span().path()).distinct()
                .toList()
        );
        assertEquals(List.of(1), findings.stream().map(finding -> finding.span().startColumn()).distinct().toList());
        assertEquals(List.of(), document.document().markup().bibliography());
        assertEquals(
            3, document.facts().sourceRecords().getFirst().fields().orElseThrow().values().size()
        );
        assertEquals(List.of(), raised(root, valid));
    }

    @Test
    void keepsUnrecognizedTripleHeadersAndUnmarkedFieldsForeign(@TempDir Path root) {
        String text = (SECTION + ENTRY).replace(". [[record,Record]]_Record_", ". [[[record")
            .replace("[horizontal.source-fields]", "[horizontal]");
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(CitationWorkspace.around(text));
        List<Finding> findings = CitationWorkspace.bibliography(this.language).findings(document);
        assertEquals(
            List.of(8, 10, UNOWNED_REQUEST, UNOWNED_BY),
            findings.stream().map(finding -> finding.span().startLine()).toList()
        );
        assertEquals(
            List.of(this.said(CitationBibliographyMessage.FOREIGN_LINE)),
            findings.stream().map(Finding::message).distinct().toList()
        );
        assertEquals(List.of(), document.facts().sourceRecords());
        assertEquals(List.of(), document.document().markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", " "})
    void reportsEachBlankLabelWithoutClaimingItDuplicatesAnother(String label, @TempDir Path root) {
        String first = ENTRY.replace("record,Record", "record," + label);
        String second = ENTRY.replace("record,Record", "copy," + label);
        assertEquals(
            List.of(
                this.said(CitationEntryMessage.NO_LABEL), this.said(CitationEntryMessage.NO_LABEL)
            ),
            raised(root, SECTION + first + "\n" + second)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "// A comment\n", "An intervening paragraph.\n"})
    void rejectsEveryRawLineBetweenAnInlineAnchorAndHeading(String gap, @TempDir Path root) {
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        String valid = CitationWorkspace.around(SECTION + ENTRY);
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(valid)));
        ParsedDocument changed = workspace.parsed(valid.replace("[[sources]]\n", "[[sources]]\n" + gap));
        assertFinding(
            CitationWorkspace.bibliography(this.language).findings(changed), "sources.adoc", 5, this.said(
                CitationBibliographyMessage.DETACHED_ANCHOR
            )
        );
        assertEquals(
            List.of("record"), changed.document().markup().bibliography().stream().map(item -> item.anchor().id())
                .toList()
        );
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(valid)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "// A comment\n", "An intervening paragraph.\n"})
    @SneakyThrows
    void rejectsEveryRawLineBetweenAnIncludedAnchorAndHeading(String gap, @TempDir Path root) {
        Path included = root.resolve(INCLUDED);
        Files.writeString(included, new NativeRecords(this.language).text(SECTION + ENTRY));
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        String document = CitationWorkspace.around("== Body\n\nRoot prose.\n\ninclude::included.adoc[]");
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(document)));
        Files.writeString(
            included, new NativeRecords(this.language).text(
                (SECTION + ENTRY).replace("[[sources]]\n", "[[sources]]\n" + gap)
            )
        );
        ParsedDocument changed = workspace.parsed(document);
        assertFinding(
            CitationWorkspace.bibliography(this.language).findings(changed), INCLUDED, 1, this.said(
                CitationBibliographyMessage.DETACHED_ANCHOR
            )
        );
        assertEquals(
            "Record", changed.document().markup().bibliography().getFirst().fields().get(CommonField.TITLE)
        );
        Files.writeString(included, new NativeRecords(this.language).text(SECTION + ENTRY));
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(document)));
    }

    @Test
    @SneakyThrows
    void acceptsAdjacentAnchorAndHeadingAcrossAnIncludeBoundary(@TempDir Path root) {
        Files.writeString(root.resolve(INCLUDED), new NativeRecords(this.language).text("== Sources\n\n" + ENTRY));
        assertEquals(List.of(), raised(root, "[[sources]]\ninclude::included.adoc[]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"== Later", "Foreign prose."})
    @SneakyThrows
    void rejectsLaterIncludedContentWithSmallerLocalNumbers(String tail, @TempDir Path root) {
        Files.writeString(root.resolve(INCLUDED), new NativeRecords(this.language).text(SECTION + ENTRY));
        Files.writeString(root.resolve("tail.adoc"), new NativeRecords(this.language).text(tail + "\n"));
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        String valid = CitationWorkspace.around("== Body\n\nRoot prose.\n\ninclude::included.adoc[]\n");
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(valid)));
        String expected = tail.startsWith("==") ? this.said(CitationBibliographyMessage.TRAILING_SECTION)
            : this.said(CitationBibliographyMessage.FOREIGN_LINE);
        assertFinding(
            CitationWorkspace.bibliography(this.language).findings(workspace.parsed(valid + "include::tail.adoc[]\n")),
            "tail.adoc", 1, expected
        );
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(valid)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"----", "....", "////", "++++"})
    @SneakyThrows
    void excludesIncludedDisplayedHeadingsAndTheHtmlFooter(String delimiter, @TempDir Path root) {
        Files.writeString(root.resolve(INCLUDED), new NativeRecords(this.language).text(SECTION + ENTRY));
        Files.writeString(
            root.resolve("tail.adoc"), new NativeRecords(this.language).text(
                delimiter + "\n== Later\nForeign prose.\n" + delimiter + "\n"
            )
        );
        assertEquals(
            List.of(), raised(
                root, """
                    include::included.adoc[]

                    include::tail.adoc[]
                    ifdef::backend-html5[]
                    ++++
                    <footer>Closing text</footer>
                    ++++
                    endif::[]
                    """
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n\n\n"})
    @SneakyThrows
    void rejectsDuplicateLabelsByEncounterOrderAcrossIncludes(String padding, @TempDir Path root) {
        Files.writeString(root.resolve("first.adoc"), new NativeRecords(this.language).text(padding + ENTRY));
        Path second = root.resolve("second.adoc");
        String distinct = ENTRY.replace("record,Record", "copy,Copy").replace("_Record_", "_Copy_");
        Files.writeString(second, new NativeRecords(this.language).text(distinct));
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        String document = CitationWorkspace.around(SECTION + "include::first.adoc[]\n\ninclude::second.adoc[]");
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(document)));
        Files.writeString(second, new NativeRecords(this.language).text(distinct.replace("Copy", "Record")));
        assertFinding(
            CitationWorkspace.bibliography(this.language).findings(workspace.parsed(document)), "second.adoc", 1,
            this.said(
                CitationBibliographyMessage.REPEATED_LABEL, "Record", Path.of("first.adoc"), padding.lines().count() + 1
            )
        );
        Files.writeString(second, new NativeRecords(this.language).text(distinct));
        assertEquals(List.of(), CitationWorkspace.bibliography(this.language).findings(workspace.parsed(document)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[sources]]\n== Sources\n\n", "\n== Sources\n\n"})
    @SneakyThrows
    void treatsRepeatedInclusionOfOneEntryAsTwoEncounters(String section, @TempDir Path root) {
        Files.writeString(root.resolve("entry.adoc"), new NativeRecords(this.language).text(ENTRY));
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            CitationWorkspace.around(section + "include::entry.adoc[]\n\ninclude::entry.adoc[]")
        );
        assertEquals(2, document.document().markup().bibliography().size());
        List<Finding> findings = CitationWorkspace.bibliography(this.language).findings(document);
        assertEquals(section.startsWith("[[sources]]") ? 1 : 2, findings.size());
        assertFinding(
            findings.stream().filter(finding -> !this.unmarked.equals(finding.message()))
                .toList(), "entry.adoc", 1, this.said(
                    CitationBibliographyMessage.REPEATED_LABEL, "Record", Path.of("entry.adoc"), 1
                )
        );
    }

    private void assertFinding(List<Finding> findings, String path, int line, String message) {
        assertEquals(1, findings.size(), findings.toString());
        Finding finding = findings.getFirst();
        assertEquals(message, finding.message());
        assertEquals(Path.of(path), finding.span().path());
        assertEquals(line, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
    }

    @Test
    void objectsToAnAnchorWithNoSectionHeadingUnderIt(@TempDir Path root) {
        assertEquals(
            List.of(this.said(CitationBibliographyMessage.HEADLESS_ANCHOR)),
            raised(root, "[[sources]]\n")
        );
    }

    @Test
    void objectsToAnAnchorSeparatedFromTheHeadingItMarks(@TempDir Path root) {
        assertEquals(
            List.of(this.said(CitationBibliographyMessage.DETACHED_ANCHOR)),
            raised(
                root,
                """
                    [[sources]]
                    This section lists what the document rests on.

                    == Sources

                    . [[storage-spec,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage of customer records
                    """
            )
        );
    }

    @Test
    void objectsToASecondEntryCarryingTheLabelOfTheFirst(@TempDir Path root) {
        assertEquals(
            List.of(
                this.said(
                    CitationBibliographyMessage.REPEATED_LABEL, "Storage Specification", Path.of("sources.adoc"), 8
                )
            ),
            raised(
                root,
                """
                    [[sources]]
                    == Sources

                    . [[storage-spec,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage of customer records

                    . [[storage-copy,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage of customer records held elsewhere
                    """
            )
        );
    }

    private List<String> raised(Path root, String bibliography) {
        return new CitationWorkspace(root, this.language)
            .raised(CitationWorkspace.around(bibliography), CitationWorkspace.bibliography(this.language));
    }

    private String said(FindingWording message, Object... arguments) {
        return WordingCatalog.carried().formatted(message, this.language, arguments);
    }
}
