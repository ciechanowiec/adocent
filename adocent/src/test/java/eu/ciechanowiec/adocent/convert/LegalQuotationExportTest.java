package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.html.HtmlConversion;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.convert.tree.LegalQuotationFixture;
import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Export exposes statutory superscripts while preserving literal quotation bytes and native blocks.
 */
@ParameterizedClass
@EnumSource(Language.class)
class LegalQuotationExportTest {

    private final Language language;

    LegalQuotationExportTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void rendersCitationSuperscriptsWithoutInterpretingOtherQuotedMarkup(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String quote = LegalQuotationFixture.UNITS + " " + LegalQuotationFixture.LITERALS;
        SafePath input = LegalQuotationFixture.written(workspace, this.language, LegalQuotationFixture.citation(quote));
        CitationReading reading = new CitationReading(workspace.parsed(input));
        List<String> evidence = reading.citations().getFirst().items().stream().flatMap(
            item -> item.quote().stream()
        ).toList();
        String original = Files.readString(input.value());
        this.assertRenderedQuotation(input, root, reading);
        assertEquals(original, Files.readString(input.value()));
        assertEquals(
            evidence, new CitationReading(workspace.parsed(input)).citations().getFirst().items().stream()
                .flatMap(item -> item.quote().stream()).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"+%s+", "++%s++", "pass:s[%s]", "pass:specialchars[%s]"})
    @SneakyThrows
    void rendersProtectedQuoteBlocksWithoutChangingTheirAttribution(String protection, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String payload = LegalQuotationFixture.UNITS + " _literal_ x^2^ {probe} & <tag>";
        String body = "[quote,Author,Work]\n____\n" + protection.formatted(payload) + "\n____\n\n"
            + "[quote]\n--\n" + protection.formatted(payload) + "\n\n"
            + "_Native emphasis_ and art. 5^1^.\n\n" + LegalQuotationFixture.citation("§ 2^3^ applies.") + "--\n\n";
        SafePath input = LegalQuotationFixture.written(workspace, this.language, body);
        SourceDocument source = new SourceDocument(input, this.language);
        String docbook = new DocbookText(source, new CitationTree(new CitationReading(workspace.parsed(input)), true))
            .rendered();
        List<String> expected = Stream.concat(
            LegalQuotationFixture.RAISED.stream(),
            Stream.concat(LegalQuotationFixture.RAISED.stream(), Stream.of("1", "3"))
        ).toList();
        assertEquals(expected, raised(docbook, "superscript"), docbook);
        assertTrue(docbook.contains("_literal_ x^2^ {probe} &amp; &lt;tag&gt;"), docbook);
        assertTrue(docbook.contains("<emphasis>Native emphasis</emphasis>"), docbook);
        assertTrue(docbook.contains("Author"), docbook);
        assertTrue(docbook.contains("Work"), docbook);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "before art. 21^2^a after|2", "art. 2^1^ and 3^2^|1,2", "§ 1^1^-1^3^|1,3",
            "x^2^ and 21^2^|''", "art. 212 and § 11|''", "art. 21^bad^|''", "ust. 2^1^|''",
            "art. 21^2^suffix|''", "art. 300(15)|''"
        }
    )
    void rendersOnlySuperscriptsWithinRecognizedUnitDesignations(String quote, String expected, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = LegalQuotationFixture.written(workspace, this.language, LegalQuotationFixture.citation(quote));
        String docbook = new DocbookText(
            new SourceDocument(input, this.language), new CitationTree(
                new CitationReading(workspace.parsed(input)), true
            )
        ).rendered();
        List<String> wanted = expected.isEmpty() ? List.of() : List.of(expected.split(","));
        assertEquals(wanted, raised(docbook, "superscript"), docbook);
    }

    @Test
    @SneakyThrows
    void leavesCodeRawPassthroughAndLiteralsOutsideQuotesAlone(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String body = """
            Outside +art. 21^2^+.

            [quote]
            ____
            `+art. 21^2^+`

            +++<strong>art. 21^2^</strong>+++

            pass:[art. 21^2^]
            ____
            """;
        SafePath input = LegalQuotationFixture.written(workspace, this.language, body);
        Path output = root.resolve("boundaries.html");
        new HtmlConversion(
            new SourceDocument(input, this.language), new CitationTree(new CitationReading(workspace.parsed(input)))
        ).into(output);
        String html = Files.readString(output);
        assertEquals(List.of(), raised(html, "sup"), html);
        assertTrue(html.contains("Outside art. 21^2^"), html);
        assertTrue(html.contains("<strong>art. 21^2^</strong>"), html);
    }

    private static List<String> raised(String text, String element) {
        return Pattern.compile("<" + element + ">([0-9]+)</" + element + ">")
            .matcher(text).results().map(match -> match.group(1)).toList();
    }

    @SneakyThrows
    private void assertRenderedQuotation(SafePath input, Path root, CitationReading reading) {
        SourceDocument source = new SourceDocument(input, this.language);
        Path output = root.resolve("quotes.html");
        new HtmlConversion(source, new CitationTree(reading)).into(output);
        String html = Files.readString(output);
        String docbook = new DocbookText(source, new CitationTree(reading, true)).rendered();
        assertEquals(LegalQuotationFixture.RAISED, raised(html, "sup"));
        assertEquals(LegalQuotationFixture.RAISED, raised(docbook, "superscript"));
        for (String rendered : List.of(html, docbook)) {
            this.assertLiteralQuotation(rendered);
        }
        assertTrue(html.contains("href=\"#record\""), html);
        assertTrue(docbook.contains("linkend=\"record\""), docbook);
    }

    private void assertLiteralQuotation(String rendered) {
        assertTrue(new CharacterReferences(rendered).resolved().contains(LegalQuotationFixture.LITERALS), rendered);
        assertFalse(rendered.contains("<script>"), rendered);
        assertFalse(rendered.contains("SHOULD-NOT-EXPAND"), rendered);
        assertTrue(rendered.contains("art. 212."), rendered);
        assertFalse(rendered.contains("21^2^"), rendered);
    }
}
