package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * One introductory paragraph before numbered paragraphs and the boundaries that keep it singular.
 */
class IntroductoryParagraphTest {

    @ParameterizedTest
    @ValueSource(strings = ".")
    void acceptsOneTerminatedOpeningBeforeNumberedParagraphs(
        String termination, @TempDir Path workspace
    ) {
        assertEquals(
            List.of(),
            findings(
                workspace,
                "This paragraph introduces the numbered paragraphs%s".formatted(termination)
                    + "%n%n. The first numbered paragraph.%n%n. The second numbered paragraph."
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"!", "?"})
    void rejectsAnOpeningWithoutTheRequiredPeriod(String mark, @TempDir Path workspace) {
        assertEquals(
            List.of(5), findings(
                workspace,
                "An opening paragraph%s%%n%%n. First paragraph.%%n%%n. Second paragraph.".formatted(mark)
            )
        );
    }

    @Test
    void retainsAnUnterminatedOpening(@TempDir Path workspace) {
        assertEquals(
            List.of(5),
            findings(
                workspace,
                "This paragraph introduces the numbered paragraphs"
                    + "%n%n. The first numbered paragraph.%n%n. The second numbered paragraph."
            )
        );
    }

    @Test
    void retainsTheOpeningWhenAnotherPlainParagraphFollows(@TempDir Path workspace) {
        assertEquals(
            List.of(5, 9),
            findings(
                workspace,
                "This paragraph introduces the numbered paragraphs."
                    + "%n%n. The numbered paragraph.%n%nAnother plain paragraph follows."
            )
        );
    }

    @Test
    void retainsAPlainParagraphAfterTheOpening(@TempDir Path workspace) {
        assertEquals(
            List.of(7),
            findings(
                workspace,
                ". The first numbered paragraph."
                    + "%n%nThe second paragraph is plain.%n%n. The third paragraph is numbered."
            )
        );
    }

    private static List<Integer> findings(Path workspace, String body) {
        String document = "= Title%n%n== Section%n%n" + body;
        return new NumberedParagraphs()
            .findings(new StructureWorkspace(workspace).parsed(document.formatted()))
            .stream()
            .map(finding -> finding.span().startLine())
            .toList();
    }
}
