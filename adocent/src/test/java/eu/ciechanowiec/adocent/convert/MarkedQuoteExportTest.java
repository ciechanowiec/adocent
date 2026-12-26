package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.html.HtmlConversion;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A citation quote marked with its language reaches a page in that language, without the raw role.
 */
class MarkedQuoteExportTest {

    private static final String SOURCE = """
        = Notes

        The gate is open.footnote:gate[%s.]

        [[sources]]
        == Sources

        . [[record,Gate Record]]_Gate Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wstęp wolny", "Wstęp; <<record>>, p. 3", "Napis \"Wstęp wolny\" wisi", "1 + 1 i C++ są", "Pokój #5 i #6",
            "Pole [...] puste", "[.lang-en]#Free# admission"
        }
    )
    void declaresTheLanguageOfEveryMarkedQuote(String wording, @TempDir Path root) {
        String items = "<<record>>, p. 1: \"[.lang-pl]#+" + wording + "+#\"; <<record>>, p. 2: \"+Open.+\"; "
            + "<<record>>, p. 3: \"[.lang-en]#+Free admission+#\"";
        String html = html(root, items);
        assertTrue(html.contains("<span class=\"lang-pl\" lang=\"pl\">" + wording + "</span>\""), html);
        assertTrue(html.contains("<span class=\"lang-en\" lang=\"en\">Free admission</span>\""), html);
        assertTrue(html.contains("\"Open.\""), html);
        assertFalse(html.contains("[.lang-pl]"), html);
        assertFalse(html.contains("+#\""), html);
    }

    @ParameterizedTest
    @CsvSource({"pl, art. 21^2^ ustawy, art. 21<sup>2</sup> ustawy", "en, Free admission, Free admission"})
    void keepsTheOnlyItemMarkedInHtmlAndDocbook(String language, String wording, String shown, @TempDir Path root) {
        String items = "<<record>>, p. 1: \"[.lang-%s]#+%s+#\"".formatted(language, wording);
        String html = html(root, items);
        assertTrue(
            html.contains("\"<span class=\"lang-%1$s\" lang=\"%1$s\">%2$s</span>\"".formatted(language, shown)), html
        );
        String docbook = docbook(root, items);
        for (String rendered : List.of(html, docbook)) {
            assertFalse(rendered.contains("[.lang-"), rendered);
        }
        assertEquals(1, docbook.split("<phrase role=\"lang-" + language + "\">", -1).length - 1, docbook);
    }

    @SneakyThrows
    private static String html(Path root, String items) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(SOURCE.formatted(items));
        Path target = root.resolve("notes.html");
        new HtmlConversion(new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input))))
            .into(target);
        return new CharacterReferences(Files.readString(target)).resolved();
    }

    private static String docbook(Path root, String items) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(SOURCE.formatted(items));
        return new DocbookText(
            new SourceDocument(input), new CitationTree(new CitationReading(workspace.parsed(input)), true)
        ).rendered();
    }
}
