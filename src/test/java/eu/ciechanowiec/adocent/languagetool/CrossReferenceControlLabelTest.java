package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CrossReferenceControlLabelTest {

    private static final String FILE = "README.adoc";

    private static final String HYPHEN = "SIGN_UP_HYPHEN";

    private static final String FIXTURE = """
        . [[join-button]]The _Sign up_ button opens enrollment.
        . The reader selects the xref:#join-button[_Sign up_] button.
        """;

    private static final int FIRST_LINE = 3;

    @Test
    void acceptsTheLiteralLabelAtItsAnchorAndItsCrossReference(@TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, FIXTURE, HYPHEN));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "xref:#join-button[_Sign up_]", "xref:#join-button[__Sign up__]",
            "xref:#join-button[\"_Sign up_\",role=action]", "<<join-button,_Sign up_>>",
            "link:join.html[_Sign up_]"
        }
    )
    void recognizesTheLabelThroughReferenceSyntax(String reference, @TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, "The reader selects the " + reference + " button.", HYPHEN));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The reader selects the xref:#join-button[Sign up] button.",
            "The reader selects the xref:#join-button[_sign up_] button.",
            "The xref:#join-button[_Sign up_] process takes time.",
            "The xref:#join-button[_Sign up button_] is blue.",
            "The xref:#join-button[_Sign up_] process button is blue."
        }
    )
    void retainsFindingsWithoutACompleteCapitalizedControlLabel(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, prose, HYPHEN).size());
    }

    @Test
    void retainsAVisibleWordSuppliedByAnInterveningReference(@TempDir Path workspace) {
        String prose = """
            [[process,process]]
            == Enrollment

            The _Sign up_ xref:#process[] button is blue.
            """;
        assertEquals(1, findings(workspace, prose, HYPHEN).size());
    }

    @Test
    void retainsAnOrdinaryNounAfterBothLabelsAtItsOriginalLocation(@TempDir Path workspace) {
        String prose = ". The sign up takes time.";
        List<LanguageToolFinding> raised = findings(workspace, FIXTURE + prose, HYPHEN);
        assertEquals(1, raised.size());
        int line = FIRST_LINE + Math.toIntExact(FIXTURE.lines().count());
        int column = prose.indexOf("sign up") + 1;
        assertEquals(
            new SourceSpan(Path.of(FILE), line, column, line, column + "sign up".length() - 1),
            raised.getFirst().finding().span()
        );
        assertEquals("sign-up", raised.getFirst().finding().replacement().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". The _Sign up_ button starts the sign up process.",
            ". The xref:#join-button[_Sign up_] button starts the sign up process.",
            ". The xref:#join-button[sign up] takes time."
        }
    )
    void locatesGenuineNounsBesideLabelsAndInsideReferences(String prose, @TempDir Path workspace) {
        List<LanguageToolFinding> raised = findings(workspace, prose, HYPHEN);
        assertEquals(1, raised.size());
        int column = prose.indexOf("sign up") + 1;
        assertEquals(
            new SourceSpan(
                Path.of(FILE), FIRST_LINE, column, FIRST_LINE, column + "sign up".length() - 1
            ),
            raised.getFirst().finding().span()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". [[join-button]]The _Zzzxqq up_ button opens enrollment.",
            ". The reader selects the xref:#join-button[_Zzzxqq up_] button."
        }
    )
    void locatesSpellingDefectsInsideBothLabelForms(String prose, @TempDir Path workspace) {
        List<LanguageToolFinding> raised = findings(workspace, prose, "MORFOLOGIK_RULE_EN_US");
        assertEquals(1, raised.size());
        int column = prose.indexOf("Zzzxqq") + 1;
        assertEquals(
            new SourceSpan(
                Path.of(FILE), FIRST_LINE, column, FIRST_LINE, column + "Zzzxqq".length() - 1
            ),
            raised.getFirst().finding().span()
        );
    }

    @SneakyThrows
    private static List<LanguageToolFinding> findings(Path workspace, String prose, String rule) {
        Path input = workspace.resolve(FILE);
        Files.writeString(input, "= Title\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed(),
            new Vocabulary(Set.of())
        ).raised().stream().filter(finding -> rule.equals(finding.rule().name())).toList();
    }
}
