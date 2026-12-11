package eu.ciechanowiec.adocent.rule.prose.fluff;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the prose under a section title written over an underline is read.
 *
 * <p>The run under such a title belongs to the title rather than opening a listing block, so the
 * prose that follows it is read like any other. Each language carries the same scenarios: the prose
 * right under the underline, after a blank line, under an anchored title, under an underline one
 * character shorter, under a title of two letters over two hyphens, and under a later title. The same
 * run opens a listing block where it is two characters longer than the line above it, where that line
 * continues a paragraph, where a block attribute line or a paragraph line of another length stands
 * above it, and inside an example block, and the prose inside that listing stays unread.
 */
class UnderlinedTitleProseTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "NAME\n----\nNote that the fee is fixed.",
            "NAME\n----\n\nNote that the fee is fixed.",
            "[[fees]]\nFees\n----\n\nNote that the fee is fixed.",
            "NAME\n---\n\nNote that the fee is fixed.",
            "Go\n--\n\nNote that the fee is fixed.",
            "NAME\n----\n\nThe fee is fixed.\n\nFees\n-----\n\nNote that the fee is fixed."
        }
    )
    void readsTheEnglishProseUnderATitleWrittenOverAnUnderline(String body) {
        assertEquals(1, new LanguageText(this.root, Language.ENGLISH).checked(new EmptyLeadIn(), body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "NAZWA\n-----\nWarto zauważyć, że opłata jest stała.",
            "NAZWA\n-----\n\nWarto zauważyć, że opłata jest stała.",
            "[[oplaty]]\nOpłaty\n------\n\nWarto zauważyć, że opłata jest stała.",
            "NAZWA\n----\n\nWarto zauważyć, że opłata jest stała.",
            "Go\n--\n\nWarto zauważyć, że opłata jest stała.",
            "NAZWA\n-----\n\nOpłata jest stała.\n\nOpłaty\n------\n\nWarto zauważyć, że opłata jest stała."
        }
    )
    void readsThePolishProseUnderATitleWrittenOverAnUnderline(String body) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(new EmptyLeadIn(), body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "NAME\n------\nNote that the fee is fixed.\n------",
            "Some words here.\nNAME\n----\nNote that the fee is fixed.\n----",
            "[source]\n--------\nNote that the fee is fixed.\n--------",
            "A paragraph line.\n----\nNote that the fee is fixed.\n----",
            "====\n\nNAME\n----\nNote that the fee is fixed.\n----\n===="
        }
    )
    void leavesTheEnglishProseOfAListingUnderAnotherRunUnread(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new EmptyLeadIn(), body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "NAZWA\n-------\nWarto zauważyć, że opłata jest stała.\n-------",
            "Kilka słów tutaj.\nNAZWA\n-----\nWarto zauważyć, że opłata jest stała.\n-----",
            "[source]\n--------\nWarto zauważyć, że opłata jest stała.\n--------",
            "Akapit tekstu.\n----\nWarto zauważyć, że opłata jest stała.\n----",
            "====\n\nNAZWA\n-----\nWarto zauważyć, że opłata jest stała.\n-----\n===="
        }
    )
    void leavesThePolishProseOfAListingUnderAnotherRunUnread(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(new EmptyLeadIn(), body), body);
    }
}
