package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The text layer of real PDFs whose extractor writes control codes into the words it reports.
 *
 * <p>Poppler writes the code of a glyph that its font maps to no character as that code. The documents
 * read here come from the PDF corpus and carry such codes: an English article whose mathematical glyphs
 * have no mapping, and a Polish act whose words open with a bell character. Both were read as carrying
 * no text at all before the codes were dropped.
 */
class PdfTextTest {

    private static final Path CORPUS = Path.of("src", "test", "resources", "pdf-corpus");

    private static final String ENGLISH = "arxiv-q-bio.pdf";

    private static final String POLISH = "pl-act-2012-health.pdf";

    private static final Pattern RUN = Pattern.compile("\\s+");

    @Test
    void readsAnEnglishArticleWhoseMathematicalGlyphsCarryControlCodes() {
        assertTrue(
            read(ENGLISH).contains(
                "The transition from clinical latency to active HIV infection is a stochastic process."
            )
        );
    }

    @Test
    void readsAPolishActWhoseWordsOpenWithABellCharacter() {
        assertTrue(read(POLISH).contains("Minister Zdrowia: B.A. Arłukowicz"));
    }

    /*
     * The line and page breaks the reading writes itself are the only codes below the space left in it.
     */
    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    void keepsNoControlCodeOfTheExtractorInTheText(String document) {
        String text = new PdfText(CORPUS.resolve(document)).read().orElseThrow();
        assertTrue(text.chars().noneMatch(code -> code < ' ' && code != '\n' && code != '\f'));
    }

    private static String read(String document) {
        return RUN.matcher(new PdfText(CORPUS.resolve(document)).read().orElseThrow()).replaceAll(" ");
    }
}
