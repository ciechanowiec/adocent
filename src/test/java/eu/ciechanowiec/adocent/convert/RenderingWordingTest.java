package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RenderingWordingTest {

    private static final int NOTE_REPETITIONS = 600;

    private static final String SOURCE = """
        = Dokument
        :toc:

        == Treść

        NOTE: Ważne objaśnienie.

        .Dane
        |===
        |Wartość
        |===
        """;

    private static final String RECORD = """
        = Potwierdzenie dostawy
        :toc:

        == Dostawa

        Dostawca potwierdził termin.footnote:[<<wiadomosc>>, treść: "+Delivery confirmed.+".]

        [[sources]]
        == Źródła

        . [[wiadomosc,Potwierdzenie dostawy]]_Potwierdzenie dostawy_
        [horizontal.source-fields]
        Tytuł:: Delivery confirmation
        Typ:: Wiadomość e-mail
        Nadawca:: anna@example.com
        Wysłano:: 22 września 2026 14:05 +02:00
        Nie zarchiwizowano:: papierowy wydruk
        """;

    @ParameterizedTest
    @ValueSource(strings = {"document.pl.adoc", "document.adoc"})
    @SneakyThrows
    void usesTheResolvedPolishLanguageInHtmlAndWord(String name, @TempDir Path root) {
        ConvertWorkspace workspace = configured(root);
        SafePath input = workspace.written(name, SOURCE);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(Set.of(OutputFormat.HTML, OutputFormat.DOCX));
        String stem = name.substring(0, name.length() - ".adoc".length());
        String html = Files.readString(root.resolve(stem + ".html"));
        assertTrue(html.contains("lang=\"pl\""));
        assertTrue(html.contains("Spis treści"));
        assertTrue(html.contains("Uwaga"));
        assertTrue(html.contains("Tabela 1."));
        DocxArchive archive = DocxArchive.read(root.resolve(stem + ".docx"));
        assertTrue(archive.text("word/styles.xml").contains("pl-PL"));
        assertTrue(archive.text("word/document.xml").contains("Ważne objaśnienie."));
        assertEquals(SOURCE, Files.readString(input.value()));
    }

    @Test
    @SneakyThrows
    void preservesCustomLabelsAndDisabledCaptions(@TempDir Path root) {
        ConvertWorkspace workspace = configured(root);
        String custom = SOURCE.replace(":toc:", ":toc:\n:toc-title: Plan\n:note-caption: Informacja\n:!table-caption:");
        SafePath input = workspace.written(custom);
        ConversionRun run = new ConversionRun(ProjectRuleSet.of(root), input);
        run.produced(Set.of(OutputFormat.HTML));
        String html = Files.readString(root.resolve("document.html"));
        assertTrue(html.contains(">Plan<"));
        assertTrue(html.contains("Informacja"));
        assertFalse(html.contains("Tabela 1."));
        assertTrue(run.previewed().html().contains("Plan"));
    }

    @Test
    @SneakyThrows
    void localizesContinuedPdfFootnotesUsingTheResolvedLanguage(@TempDir Path root) {
        ConvertWorkspace workspace = configured(root);
        SafePath input = workspace.written(
            "notes.adoc", "= Przypisy\n\nZdanie.footnote:[" + "Dalsze objaśnienie. ".repeat(NOTE_REPETITIONS) + "]\n"
        );
        new ConversionRun(ProjectRuleSet.of(root), input).produced(Set.of(OutputFormat.PDF));
        String text = pdfText(root.resolve("notes.pdf"));
        assertTrue(text.contains("(ciąg dalszy)"), text);
        assertFalse(text.contains("(continued)"));
    }

    @Test
    @SneakyThrows
    void preservesPolishSourceLabelsAndExactQuotedWordingInEveryExport(@TempDir Path root) {
        ConvertWorkspace workspace = configured(root);
        SafePath input = workspace.written("sources.pl.adoc", RECORD);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(
            Set.of(OutputFormat.HTML, OutputFormat.PDF, OutputFormat.DOCX)
        );
        String html = Files.readString(root.resolve("sources.pl.html"));
        String pdf = pdfText(root.resolve("sources.pl.pdf"));
        DocxArchive archive = DocxArchive.read(root.resolve("sources.pl.docx"));
        String word = archive.text("word/document.xml") + archive.text("word/footnotes.xml");
        for (String output : List.of(html, pdf, word)) {
            assertTrue(output.contains("Wysłano"), output);
            assertTrue(output.contains("Delivery confirmed."), output);
            assertFalse(output.contains("Sent on"), output);
            assertFalse(output.contains("source.field.sentOn"), output);
        }
        assertEquals(RECORD, Files.readString(input.value()));
    }

    @SneakyThrows
    private static String pdfText(Path file) {
        Process process = new ProcessBuilder("pdftotext", file.toString(), "-").start();
        try (InputStream output = process.getInputStream()) {
            String text = new String(output.readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(0, process.waitFor());
            return text;
        } finally {
            process.destroy();
        }
    }

    @SneakyThrows
    private static ConvertWorkspace configured(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Files.writeString(
            root.resolve(".adocent/adocent.yaml"), "version: " + new JarVersion().reported() + "\ndefaultLanguage: pl\n"
        );
        return workspace;
    }
}
