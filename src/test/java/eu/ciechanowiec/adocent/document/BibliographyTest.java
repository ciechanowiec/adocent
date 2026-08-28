package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.SourceClass;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BibliographyTest {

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
        assertEquals(List.of("Type"), List.copyOf(last.fields().keySet()));
        assertEquals("Bare Source", last.label());
        assertEquals(Fixtures.span("book.adoc 18:1-18:35"), last.span());
    }

    @Test
    void skipsAnAttributeLineWithoutStoppingAtIt(@TempDir Path workspace) {
        BibliographyEntry first = read(workspace).getFirst();
        assertEquals(
            List.of("Type", "Archived as", "SHA-256"), List.copyOf(first.fields().keySet())
        );
        assertEquals("docs/archive/report.pdf", first.fields().get("Archived as"));
    }

    private static List<BibliographyEntry> read(Path workspace) {
        return new Fixtures(workspace).parsed("book.adoc", SOURCES, Language.ENGLISH).markup().bibliography();
    }
}
