package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * One introductory paragraph before numbered paragraphs and the boundaries that keep it singular.
 */
@ParameterizedClass
@EnumSource(Language.class)
class IntroductoryParagraphTest {

    private final Language language;

    IntroductoryParagraphTest(Language language) {
        this.language = language;
    }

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
                    + "%n%n. The clerk receives materials.%n%n. The clerk sends materials."
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"!", "?"})
    void rejectsAnOpeningWithoutTheRequiredPeriod(String mark, @TempDir Path workspace) {
        assertEquals(
            List.of(5), findings(
                workspace,
                "An opening paragraph%s%%n%%n. The clerk receives materials.%%n%%n. The clerk sends materials."
                    .formatted(mark)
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
                    + "%n%n. The clerk receives materials.%n%n. The clerk sends materials."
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
                    + "%n%n. The clerk receives materials.%n%nAnother plain paragraph follows."
            )
        );
    }

    @Test
    void reportsAPlainParagraphAndTheNumberingItInterrupts(@TempDir Path workspace) {
        assertEquals(
            List.of(7, 9),
            findings(
                workspace,
                ". The clerk receives materials."
                    + "%n%nThe second paragraph is plain.%n%n. The clerk sends materials."
            )
        );
    }

    private List<Integer> findings(Path workspace, String body) {
        String document = "= Title%n%n== Section%n%n" + body;
        return new NumberedParagraphs()
            .findings(new StructureWorkspace(workspace, this.language).parsed(document.formatted()))
            .stream()
            .map(finding -> finding.span().startLine())
            .toList();
    }
}
