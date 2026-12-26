package eu.ciechanowiec.adocent.rule.markup.character;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A double hyphen written inside a fenced code block, in English and in Polish.
 *
 * <p>A fenced code block is a listing block, so a double hyphen there is part of a command rather
 * than a dash, and it is left alone, as it is in a listing block drawn with hyphens. The wording
 * written after the closing fence is wording again and keeps its finding.
 */
class FencedDashesTest {

    private static final String ENGLISH_WORDING = "Stop the container -- then wait.";

    private static final String POLISH_WORDING = "Zatrzymaj kontener -- potem czekaj.";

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
    void leavesADoubleHyphenInsideAFenceAlone(int fence) {
        String english = FENCES.get(fence).formatted("docker rm container -- run it");
        String polish = FENCES.get(fence).formatted("docker rm kontener -- uruchom go");
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(dashes(), english), english);
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(dashes(), polish), polish);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void reportsADoubleHyphenInTheWordingAfterTheClosingFence(int fence) {
        String english = FENCES.get(fence).formatted("docker ps") + BREAK + ENGLISH_WORDING;
        String polish = FENCES.get(fence).formatted("ls") + BREAK + POLISH_WORDING;
        List<Finding> englishFound = new LanguageText(this.root, Language.ENGLISH).checked(dashes(), english);
        List<Finding> polishFound = new LanguageText(this.root, Language.POLISH).checked(dashes(), polish);
        assertEquals(1, englishFound.size(), english);
        assertEquals(1, polishFound.size(), polish);
        assertEquals(english.lines().count() + TITLE_LINES, englishFound.getFirst().span().startLine(), english);
        assertEquals(polish.lines().count() + TITLE_LINES, polishFound.getFirst().span().startLine(), polish);
    }

    private static NoDashes dashes() {
        return new NoDashes(new Vocabulary(Set.of()));
    }
}
