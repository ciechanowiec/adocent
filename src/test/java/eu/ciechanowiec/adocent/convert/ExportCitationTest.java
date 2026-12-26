package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.html.HtmlConversion;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Derived exports consume citation escapes without changing source files or literal reference text.
 */
class ExportCitationTest {

    private static final Pattern IDENTITY = Pattern.compile("Identity: [^<]+\\.");

    private static final Pattern OPEN_LABEL = Pattern.compile("The label is \\[open]\\.");

    private static final String CLAIM = """
        The gate is open.footnote:gate[<<record.v1>>, p. 1: "+The `gate` is
        open; <<record.v1>> and C:\\notes ends [here\\].+";
        <<record.v1>>, p. 2: "+The token is \\\\].+".]

        The gate is open.footnote:gate[]

        Outside `outside\\]` and <<record.v1>> remain as written.
        """;

    private static final String SOURCE = """
        = Notes

        The document name is {docname}{docfilesuffix}.

        include::claim.adoc[]

        [[sources]]
        == Sources

        . [[record.v1,Gate Record]]_Gate Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    @Test
    @SneakyThrows
    void preparesOnlyQuoteSpansAndCitationReferencesIncludingReuses(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written("claim.adoc", CLAIM);
        SafePath input = workspace.written(SOURCE);
        ParsedDocument document = workspace.parsed(input);
        String wordSource = characters(
            new DocbookText(
                new SourceDocument(input), new CitationTree(new CitationReading(document), true)
            ).rendered()
        );
        assertEquals(
            2, Pattern.compile("C:" + Pattern.quote("\\notes ends [here].")).matcher(wordSource).results().count(),
            wordSource
        );
        assertTrue(wordSource.contains("open; <<record.v1>> and C:\\notes ends [here]."), wordSource);
        assertTrue(wordSource.contains("outside\\]"), wordSource);
        assertTrue(wordSource.contains("<link linkend=\"record.v1\">Gate Record</link>"), wordSource);
        assertEquals(SOURCE, Files.readString(input.value()));
        assertEquals(CLAIM, Files.readString(root.resolve("claim.adoc")));
    }

    @Test
    @SneakyThrows
    void rendersPreparedHtmlAndDocbookWithLiteralTextAndOriginalDocumentAttributes(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written("claim.adoc", CLAIM);
        SafePath input = workspace.written(SOURCE);
        ParsedDocument document = workspace.parsed(input);
        SourceDocument source = new SourceDocument(input);
        Path target = root.resolve("notes.html");
        new HtmlConversion(source, new CitationTree(new CitationReading(document))).into(target);
        String html = characters(Files.readString(target));
        String docbook = characters(
            new DocbookText(source, new CitationTree(new CitationReading(document), true)).rendered()
        );
        for (String rendered : List.of(html, docbook)) {
            assertTrue(rendered.contains("open; <<record.v1>> and C:\\notes ends [here]."), rendered);
            assertTrue(rendered.contains("The token is \\]."), rendered);
            assertFalse(rendered.contains("[here\\]"), rendered);
        }
        assertTrue(html.contains("The document name is document.adoc."), html);
        assertTrue(html.contains("`gate`"), html);
        assertTrue(docbook.contains("`gate`"), docbook);
        assertEquals(CLAIM, Files.readString(root.resolve("claim.adoc")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ":docdate: 2001-02-03\n:doctime: 04:05:06 UTC\n"})
    @SneakyThrows
    void preservesNativeFileDatesIncludesAndResourcesWithoutLeakingTheProcessor(String overrides, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.carried("picture.png");
        workspace.written("chapter.adoc", "== Child\n\nimage::picture.png[Picture]\n\n" + CLAIM);
        String inputText = SOURCE.replace("= Notes\n", "= Notes\n" + overrides)
            .replace(
                "The document name is {docname}{docfilesuffix}.",
                "Identity: {docname}{docfilesuffix}|{docdate}|{doctime}|{docdatetime}."
            ).replace("include::claim.adoc[]", "== Parent\n\ninclude::chapter.adoc[leveloffset=+1]");
        SafePath input = workspace.written(inputText);
        Files.setLastModifiedTime(input.value(), FileTime.from(Instant.parse("2004-05-06T07:08:09Z")));
        ParsedDocument document = workspace.parsed(input);
        Path repaired = root.resolve("repaired.html");
        Path nativeOutput = root.resolve("native.html");
        new HtmlConversion(new SourceDocument(input), new CitationTree(new CitationReading(document))).into(repaired);
        new AsciidoctorEngine().rendered(
            input.value().toFile(), Options.builder().safe(SafeMode.UNSAFE)
                .standalone(true).baseDir(root.toFile()).toFile(nativeOutput.toFile()).build()
        );
        String html = characters(Files.readString(repaired));
        String nativeHtml = characters(Files.readString(nativeOutput));
        assertEquals(
            IDENTITY.matcher(nativeHtml).results().map(MatchResult::group).toList(),
            IDENTITY.matcher(html).results().map(MatchResult::group).toList()
        );
        assertTrue(html.contains("<h3 id=\"_child\">Child</h3>"), html);
        assertTrue(html.contains("src=\"picture.png\""), html);
        assertTrue(html.contains("ends [here]."), html);
        assertTrue(nativeHtml.contains("ends [here\\]."), nativeHtml);
        assertEquals(inputText, Files.readString(input.value()));
    }

    @Test
    @SneakyThrows
    void repairsNativeListAndTableCitationsWhilePreservingDisplayedCounterparts(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String note = "footnote:[<<record.v1>>, p. 1: \"+The label is [open\\].+\".]";
        String contexts = "A paragraph." + note + "\n\n* A list item." + note
            + "\n\n|===\n|A table cell." + note + "\n|===\n\n"
            + "[cols=\"a\"]\n|===\n|An AsciiDoc cell." + note + "\n|===\n\n"
            + "[cols=\"l\"]\n|===\n|A literal cell." + note + "\n|===\n\n"
            + "[source,asciidoc]\n----\nA displayed citation." + note + "\n----\n";
        workspace.written("claim.adoc", contexts);
        SafePath input = workspace.written(SOURCE);
        Path output = root.resolve("contexts.html");
        new HtmlConversion(new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input))))
            .into(output);
        String html = characters(Files.readString(output));
        String docbook = characters(
            new DocbookText(
                new SourceDocument(input),
                new CitationTree(new CitationReading(workspace.parsed(input)), true)
            ).rendered()
        );
        String literal = "A literal cell." + note;
        assertTrue(docbook.contains(literal), docbook);
        assertEquals(4, OPEN_LABEL.matcher(docbook).results().count(), docbook);
        assertEquals(4, OPEN_LABEL.matcher(html).results().count(), html);
        assertTrue(html.contains("[open\\]"), html);
        assertTrue(html.contains("A displayed citation.footnote:"), html);
        assertTrue(html.contains(literal), html);
        assertEquals(contexts, Files.readString(root.resolve("claim.adoc")));
    }

    private static String characters(String rendered) {
        return new CharacterReferences(rendered).resolved();
    }
}
