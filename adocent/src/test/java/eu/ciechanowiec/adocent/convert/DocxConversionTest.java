package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.StagedResources;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * What a DOCX conversion writes: a table of contents, the language of the document, the styles of the
 * reference document it is written against and the highlighting of the code it shows.
 *
 * <p>Every document is converted by a whole run, so each property is read from the archive a writer
 * of the project would open.
 */
class DocxConversionTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final String STYLES = "word/styles.xml";

    private static final String ENGLISH = "= Title\n\n== Section\n\nSaid.\n";

    private static final String POLISH = "= Tytuł\n:lang: pl\n\n== Rozdział\n\nPowiedziane.\n";

    private static final String CODE = """
        = Code
        :source-highlighter: rouge
        %s
        == Listing

        [source,java]
        ----
        int alpha = 1; // counted
        ----
        """;

    private static final String REFERENCE = """
        convert:
          docx:
            referenceDocument: custom.docx
        """;

    private static final String MARKER
        = "<w:style w:type=\"paragraph\" w:customStyle=\"1\" w:styleId=\"ProjectMarker\">"
            + "<w:name w:val=\"Project Marker\" /></w:style>";

    private static final String MINIMAL
        = "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
            + "<w:docDefaults><w:rPrDefault><w:rPr><w:lang w:val=\"en-US\" /></w:rPr></w:rPrDefault></w:docDefaults>"
            + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\" /></w:style>"
            + "</w:styles>";

    private static final Pattern EMBEDDED = Pattern.compile("r:embed=\"([^\"]+)\"");

    private static final Pattern DEPTH = Pattern.compile("TOC \\\\o (?:&quot;|\")1-5(?:&quot;|\")");

    private static final Pattern CONTENTS_TITLE = Pattern.compile(
        "<w:p>(?:(?!</w:p>).)*?w:val=\"TOCHeading\".*?</w:p>", Pattern.DOTALL
    );

    private static final Pattern LANGUAGE
        = Pattern.compile("<w:docDefaults>.*?<w:lang\\b[^>]*\\bw:val=\"([^\"]+)\"", Pattern.DOTALL);

    private static final Pattern COMMENT = Pattern.compile(
        "<w:style\\b[^>]*w:styleId=\"CommentTok\".*?</w:style>", Pattern.DOTALL
    );

    @Test
    void writesATableOfContentsOfFiveLevels(@TempDir Path root) {
        String document = converted(root, "document.adoc", ENGLISH).text(DOCUMENT);
        assertTrue(DEPTH.matcher(document).find(), document);
    }

    @ParameterizedTest
    @CsvSource({"document.adoc, Table of Contents", "dokument.pl.adoc, Spis treści"})
    void titlesTheTableOfContentsInTheLanguageOfTheDocument(String name, String title, @TempDir Path root) {
        String text = name.contains(".pl.") ? POLISH : ENGLISH;
        String document = converted(root, name, text).text(DOCUMENT);
        String heading = CONTENTS_TITLE.matcher(document).results().map(MatchResult::group).findFirst().orElseThrow();
        assertEquals(title, WordRun.text(heading));
    }

    @ParameterizedTest
    @CsvSource({"document.adoc, en-US", "dokument.pl.adoc, pl-PL"})
    void writesTheDocumentInItsLanguage(String name, String tag, @TempDir Path root) {
        String text = name.contains(".pl.") ? POLISH : ENGLISH;
        String styles = converted(root, name, text).text(STYLES);
        assertEquals(tag, LANGUAGE.matcher(styles).results().map(match -> match.group(1)).findFirst().orElseThrow());
    }

    @Test
    @SneakyThrows
    void stylesTheArchiveAfterTheReferenceDocumentTheProjectConfigured(@TempDir Path root) {
        configured(root, REFERENCE);
        DocxArchive carried = DocxArchive.read(StagedResources.reference());
        carried.with(STYLES, carried.text(STYLES).replace("</w:styles>", MARKER + "</w:styles>"))
            .writtenTo(root.resolve("custom.docx"));
        assertTrue(converted(root, "document.adoc", ENGLISH).text(STYLES).contains("w:styleId=\"ProjectMarker\""));
    }

    @Test
    @SneakyThrows
    void writesAWholeDocumentAgainstAReferenceOfAlmostNoStyles(@TempDir Path root) {
        configured(root, REFERENCE);
        new DocxArchive(Map.of(STYLES, MINIMAL.getBytes(StandardCharsets.UTF_8)))
            .writtenTo(root.resolve("custom.docx"));
        DocxArchive written = converted(root, "document.adoc", ENGLISH);
        assertTrue(WordRun.text(written.text(DOCUMENT)).contains("Said."));
        assertTrue(written.text(STYLES).contains("w:styleId=\"Normal\""));
        assertTrue(written.carries("word/settings.xml"));
        assertTrue(written.carries("word/fontTable.xml"));
    }

    @Test
    @SneakyThrows
    void refusesAReferenceDocumentThatIsNoArchiveAndSaysSo(@TempDir Path root) {
        configured(root, REFERENCE);
        Path reference = Files.writeString(root.resolve("custom.docx"), "plain");
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        ConversionRun run = new ConversionRun(ProjectRuleSet.of(root), workspace.written("document.adoc", ENGLISH));
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> run.produced(Set.of(OutputFormat.DOCX), OutputPlacement.beside())
        );
        assertEquals(
            "The reference document %s is not a DOCX archive".formatted(reference), refusal.getMessage()
        );
        assertFalse(Files.exists(root.resolve("document.docx")));
    }

    @ParameterizedTest
    @CsvSource({"floating, footnotes", "end, endnotes"})
    void resolvesEveryPictureANoteDrawsInTheRelationshipsOfItsNotes(
        String placement, String notes, @TempDir Path root
    ) {
        configured(root, "convert:\n  footnotes: " + placement + "\n");
        ConvertWorkspace.at(root).carried("picture.png");
        DocxArchive archive = converted(
            root, "notes.adoc", "= Notes\n\nSaid.footnote:[Shown image:picture.png[Picture].]\n"
        );
        String relationships = archive.text("word/_rels/" + notes + ".xml.rels");
        List<String> drawn = EMBEDDED.matcher(archive.text("word/" + notes + ".xml")).results()
            .map(found -> found.group(1)).toList();
        assertFalse(drawn.isEmpty(), archive.text("word/" + notes + ".xml"));
        drawn.forEach(id -> assertTrue(relationships.contains("Id=\"" + id + "\""), relationships));
    }

    @Test
    void highlightsCodeInTheThemeTheDocumentNames(@TempDir Path left, @TempDir Path right) {
        String plain = comment(converted(left, "document.adoc", CODE.formatted("")));
        String named = comment(converted(right, "document.adoc", CODE.formatted(":rouge-style: monokai\n")));
        assertNotEquals(plain, named);
    }

    private static String comment(DocxArchive archive) {
        return COMMENT.matcher(archive.text(STYLES)).results().map(MatchResult::group).findFirst().orElseThrow();
    }

    private static DocxArchive converted(Path root, String name, String text) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        new ConversionRun(ProjectRuleSet.of(root), workspace.written(name, text)).produced(
            Set.of(OutputFormat.DOCX), OutputPlacement.beside()
        );
        return DocxArchive.read(root.resolve(name.replace(".adoc", ".docx")));
    }

    @SneakyThrows
    private static void configured(Path root, String yaml) {
        Path file = root.resolve(".adocent/adocent.yaml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "version: " + new JarVersion().reported() + "\n" + yaml);
    }
}
