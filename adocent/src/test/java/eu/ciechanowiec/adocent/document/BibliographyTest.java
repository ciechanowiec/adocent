package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.bibliography.Bibliography;
import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BibliographyTest {

    private static final String INCLUDED = """
        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Title:: Record
        Request of:: 20 September 2026
        By:: email
        """;

    private static final String SOURCES = """
        [[sources]]
        = Sources

        . [[archived,Archived Source]]_Archived Source_
        [horizontal.source-fields]
        Type:: Report
        Archived as:: docs/archive/report.pdf
        SHA-256:: 0f1e2d

        . [[requested,Requested Source]]_Requested Source_
        Type:: Letter
        Request of:: 2026-01-01
        By:: The office of nobody

        . [[withheld,Withheld Source]]_Withheld Source_
        Not archived:: the publisher withholds it

        . [[bare,Bare Source]]_Bare Source_
        Type:: Book

        A paragraph that no longer belongs to the entry above it.
        """;

    @ParameterizedTest
    @ValueSource(strings = {"----", "....", "////", "++++"})
    void readsAnIncludedSectionDespiteLocalNumbersCollidingWithDisplayedLines(String delimiter, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("included.adoc", "\n" + INCLUDED);
        DocumentSource source = fixtures.sources(
            "= Notes\n" + delimiter + "\nDisplayed text\n" + delimiter
                + "\n\n== Body\n\nOrdinary prose.\n\ninclude::included.adoc[]\n"
        );
        List<BibliographyEntry> entries = new Bibliography(source).all();
        assertEquals(List.of("record"), entries.stream().map(entry -> entry.anchor().id()).toList());
        assertEquals("Record", entries.getFirst().fields().get(CommonField.TITLE));
        assertEquals(Fixtures.span("included.adoc 5:1-5:27"), entries.getFirst().span());
        assertEquals("== Sources", new SourcesSection(source).heading().orElseThrow().text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"----", "....", "////", "++++"})
    void excludesIncludedBibliographyMarkupInsideDisplayedLines(String delimiter, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("included.adoc", delimiter + "\n" + INCLUDED + delimiter + "\n");
        DocumentSource source = fixtures.sources("= Notes\n\n== Body\n\nOrdinary prose.\n\ninclude::included.adoc[]\n");
        assertEquals(List.of(), new Bibliography(source).all());
        assertEquals(List.of(), new SourcesSection(source).anchor().stream().toList());
    }

    @Test
    void classifiesEveryEntryByTheFieldsItCarries(@TempDir Path workspace) {
        List<BibliographyEntry> entries = read(workspace);
        assertEquals(
            List.of("archived", "requested", "withheld", "bare"),
            entries.stream().map(entry -> entry.anchor().id()).toList()
        );
        assertEquals(
            List.of(
                SourceClass.ARCHIVED_FILE,
                SourceClass.REQUEST,
                SourceClass.NOT_ARCHIVABLE,
                SourceClass.UNCLASSIFIED
            ),
            entries.stream().map(BibliographyEntry::sourceClass).toList()
        );
    }

    @Test
    void stopsReadingFieldsWhereTheEntryStopsBeingWritten(@TempDir Path workspace) {
        BibliographyEntry last = read(workspace).getLast();
        assertEquals(List.of(CommonField.TYPE), List.copyOf(last.fields().keySet()));
        assertEquals("Bare Source", last.label());
        assertEquals(Fixtures.span("book.adoc 18:1-18:35"), last.span());
    }

    @Test
    void skipsAnAttributeLineWithoutStoppingAtIt(@TempDir Path workspace) {
        BibliographyEntry first = read(workspace).getFirst();
        assertEquals(
            List.of(CommonField.TYPE, AccessField.ARCHIVED_AS, AccessField.SHA_256), List.copyOf(
                first.fields().keySet()
            )
        );
        assertEquals("docs/archive/report.pdf", first.fields().get(AccessField.ARCHIVED_AS));
    }

    private static List<BibliographyEntry> read(Path workspace) {
        return new Fixtures(workspace).parsed("book.adoc", SOURCES, Language.ENGLISH).document().markup()
            .bibliography();
    }
}
