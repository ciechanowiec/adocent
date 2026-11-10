package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The plural ending in parentheses written inside a fenced code block, in English and in Polish.
 *
 * <p>A fenced code block is a listing block, so what it holds is code rather than wording, and an
 * ending in parentheses there is left alone, as it is in a listing block drawn with hyphens. The
 * wording written after the closing fence is wording again and keeps its finding.
 */
class FencedPluralsTest {

    private static final String ENGLISH_WORDING = "Remove the container(s) now.";

    private static final String POLISH_WORDING = "Usuń plik(i) teraz.";

    private static final String BREAK = "\n\n";

    /*
     * The lines the title and the blank line under it take before the text of the document.
     */
    private static final int TITLE_LINES = 2;

    /*
     * Each fence holds the code line written in its place, under an opening line with a language,
     * under a bare opening line, and around a line that opens with three backticks and a language
     * while the fence is open, which closes nothing.
     */
    private static final List<String> FENCES = List.of(
        "```bash\n%s\n```", "```\n%s\n```", "```bash\n```text\n%s\n```"
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void leavesAnEndingInsideAFenceAlone(int fence) {
        String english = FENCES.get(fence).formatted("docker rm container(s)");
        String polish = FENCES.get(fence).formatted("rm plik(i)");
        assertEquals(List.of(), this.inEnglish(english), english);
        assertEquals(List.of(), this.inPolish(polish), polish);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void reportsAnEndingInTheWordingAfterTheClosingFence(int fence) {
        String english = FENCES.get(fence).formatted("docker ps") + BREAK + ENGLISH_WORDING;
        String polish = FENCES.get(fence).formatted("ls") + BREAK + POLISH_WORDING;
        List<Finding> englishFound = this.inEnglish(english);
        List<Finding> polishFound = this.inPolish(polish);
        assertEquals(1, englishFound.size(), english);
        assertEquals(1, polishFound.size(), polish);
        assertEquals(english.lines().count() + TITLE_LINES, englishFound.getFirst().span().startLine(), english);
        assertEquals(polish.lines().count() + TITLE_LINES, polishFound.getFirst().span().startLine(), polish);
    }

    private List<Finding> inEnglish(String body) {
        return new LanguageText(this.root, Language.ENGLISH).checked(new OptionalPlurals(), body);
    }

    private List<Finding> inPolish(String body) {
        return new LanguageText(this.root, Language.POLISH).checked(new OptionalPlurals(), body);
    }
}
