package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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

class PairedPunctuationTest {

    private static final char POLISH_OPENING_QUOTE = 0x201E;

    private static final RuleId UNPAIRED_BRACKETS = RuleId.of(
        "LanguageTool", "EN_UNPAIRED_BRACKETS"
    );

    private static final RuleId UNPAIRED_QUOTES = RuleId.of(
        "LanguageTool", "EN_UNPAIRED_QUOTES"
    );

    private static final RuleId POLISH_UNPAIRED = RuleId.of(
        "LanguageTool", "PL_UNPAIRED_BRACKETS"
    );

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void raisesNoUnpairedBracketForAParenthesisSpanningSentences(@TempDir Path workspace) {
        List<RuleId> raised = rulesOf(
            workspace,
            "The report arrived. (The cache was full. New entries were rejected.)%n"
        );
        assertFalse(raised.contains(UNPAIRED_BRACKETS));
    }

    @Test
    void raisesNoUnpairedQuoteForAQuotationSpanningSentences(@TempDir Path workspace) {
        List<RuleId> raised = rulesOf(
            workspace,
            "The operator said, \"The cache was full. New entries were rejected.\"%n"
        );
        assertFalse(raised.contains(UNPAIRED_QUOTES));
    }

    /*
     * The punctuation a citation footnote carries is the source's rather than the author's, and the
     * engine never reads it, so it neither pairs nor unpairs the prose the footnote is attached to.
     */
    @Test
    void readsNoQuotationMarkOfACitationFootnoteAsPairingTheProse(@TempDir Path workspace) {
        List<RuleId> raised = rulesOf(
            workspace,
            "The operator said it plainly.footnote:evidence[The log reads \"unclosed.]%n"
        );
        assertFalse(raised.contains(UNPAIRED_QUOTES));
    }

    @Test
    void raisesAnUnpairedQuoteOfTheProseThoughAFootnoteWouldHaveClosedIt(@TempDir Path workspace) {
        List<RuleId> raised = rulesOf(
            workspace,
            "The operator said, \"The cache was full.footnote:evidence[The log reads \" here.]%n"
        );
        assertTrue(raised.contains(UNPAIRED_QUOTES));
    }

    @Test
    void raisesAnUnpairedBracketWhenTheParagraphNeverClosesIt(@TempDir Path workspace) {
        List<RuleId> raised = rulesOf(
            workspace,
            "The report arrived. (The cache was full. New entries were rejected.%n"
        );
        assertTrue(raised.contains(UNPAIRED_BRACKETS));
    }

    @Test
    void raisesAnUnpairedQuoteWhenTheParagraphNeverClosesIt(@TempDir Path workspace) {
        List<RuleId> raised = rulesOf(
            workspace,
            "The operator said, \"The cache was full. New entries were rejected.%n"
        );
        assertTrue(raised.contains(UNPAIRED_QUOTES));
    }

    /*
     * Polish reads brackets and quotation marks with one rule, so a parenthesis or a quotation that
     * spans sentences is judged by the whole paragraph, and so is a pair left open beside it.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "Raport dotarł. (Pamięć była pełna. Nowe wpisy odrzucono).%n",
            "Operator powiedział: \"Pamięć była pełna. Nowe wpisy odrzucono.\"%n"
        }
    )
    void raisesNoPolishUnpairedMarkForAPairSpanningSentences(String prose, @TempDir Path workspace) {
        assertFalse(rulesOf(workspace, prose, Language.POLISH).contains(POLISH_UNPAIRED));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Raport dotarł. (Pamięć była pełna. Nowe wpisy odrzucono.%n",
            "Raport dotarł. (Pamięć była pełna. Nowe wpisy odrzucono). " + POLISH_OPENING_QUOTE + "Operator milczał.%n"
        }
    )
    void raisesAPolishUnpairedMarkWhenTheParagraphLeavesAPairOpen(String prose, @TempDir Path workspace) {
        assertTrue(rulesOf(workspace, prose, Language.POLISH).contains(POLISH_UNPAIRED));
    }

    private static List<RuleId> rulesOf(Path workspace, String prose) {
        return rulesOf(workspace, prose, Language.ENGLISH);
    }

    private static List<RuleId> rulesOf(Path workspace, String prose, Language language) {
        return new LanguageToolCheck(parsed(workspace, "= Title%n%n" + prose, language), NOTHING)
            .raised().stream().map(LanguageToolFinding::rule).toList();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose, Language language) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
