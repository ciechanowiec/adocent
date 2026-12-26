package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.line.MarkupBlock;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.markup.code.CodeSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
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

/**
 * Literal backticks inside a protected example do not close its enclosing code span.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CodeSpanTest {

    private static final String PROTECTED = "``+``X-Content-Type-Options``footnote:[A note.]+``";

    private static final String UNPROTECTED = "`footnote:[A live note.]`";

    private static final Path INPUT = Path.of("README.adoc");

    private static final int SOURCE_LINE = 3;

    @TempDir
    private Path root;

    private final Language language;

    CodeSpanTest(Language language) {
        this.language = language;
    }

    @Test
    void retainsTheWholeProtectedSpanAndItsOriginalCoordinates() {
        String text = "Shown " + PROTECTED + " beside " + UNPROTECTED + ".";
        MarkupLine line = new MarkupLine(new SourceLine(INPUT, SOURCE_LINE, text), MarkupBlock.PROSE);
        List<CodeSpan> spans = CodeSpan.in(line);
        assertEquals(
            List.of(PROTECTED, UNPROTECTED),
            spans.stream().map(span -> text.substring(span.start(), span.end())).toList()
        );
        assertFalse(spans.getFirst().interpreted());
        assertTrue(spans.getFirst().unconstrained());
        assertEquals(text.indexOf(PROTECTED) + 1, spans.getFirst().column());
        assertEquals(text.indexOf(PROTECTED) + PROTECTED.length() + 1, spans.getFirst().following());
        assertTrue(spans.getLast().interpreted());
        assertFalse(spans.getLast().unconstrained());
        assertEquals(text.indexOf(UNPROTECTED) + 1, spans.getLast().column());
        assertEquals(".", spans.getLast().tail());
    }

    @Test
    void acceptsTheReadmeFootnoteExampleAndConfirmsThatItRendersLiterally() {
        assertEquals(List.of(), new AnchorInCodeSpan().findings(this.parsed(PROTECTED)));
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            String html = engine.convert(PROTECTED, Options.builder().safe(SafeMode.SECURE).standalone(false).build());
            assertTrue(html.contains("<code>``X-Content-Type-Options``footnote:[A note.]</code>"), html);
            assertFalse(html.contains("id=\"_footnoteref_"), html);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"``+``[[example]]``+``", "`+[[example]]+`", "``+`footnote:[A note.]`+``"})
    void acceptsProtectedAnchorAndFootnoteExamples(String text) {
        assertEquals(List.of(), new AnchorInCodeSpan().findings(this.parsed(text)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"`[[example]]`", "`footnote:[A note.]`"})
    void stillReportsUnprotectedMacros(String text) {
        assertEquals(1, new AnchorInCodeSpan().findings(this.parsed(text)).size());
    }

    @Test
    void reportsAnUnprotectedMacroAfterAProtectedExampleAtItsOriginalColumn() {
        String text = "Shown " + PROTECTED + " beside " + UNPROTECTED + ".";
        List<Finding> findings = new AnchorInCodeSpan().findings(this.parsed(text));
        assertEquals(1, findings.size());
        assertEquals(INPUT, findings.getFirst().span().path());
        assertEquals(SOURCE_LINE, findings.getFirst().span().startLine());
        assertEquals(text.indexOf(UNPROTECTED) + 1, findings.getFirst().span().startColumn());
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path input = this.root.resolve(INPUT);
        Files.writeString(input, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
