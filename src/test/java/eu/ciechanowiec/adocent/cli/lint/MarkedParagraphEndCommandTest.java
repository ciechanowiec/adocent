package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/**
 * Where a paragraph marked with another language ends, so that the wording after it returns to the
 * document language.
 *
 * <p>An example block attached to a numbered paragraph often holds one marked paragraph, and the next
 * numbered paragraph follows the closing delimiter of the block without a blank line. Each language
 * carries the same scenario: the marked paragraph ends at the delimiter, and the next numbered
 * paragraph is read in the document language rather than in the language of the example.
 */
class MarkedParagraphEndCommandTest {

    private static final String RULE_FIELD = "rule";

    @Test
    void returnsToPolishAfterAnEnglishExampleAttachedToANumberedParagraph(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes.pl.adoc";
        run.document(
            document, """
                = Test

                . Pierwszy akapit opisuje zasadę.
                +
                [.bad-example]
                ====
                [.lang-en]
                Each volunteer receives his badge at the entrance.
                ====
                . Drugi akapit opisuje kolejną zasadę dotyczącą imion.
                """
        );
        List<String> identifiers = identifiers(MarkedLanguageCommandTest.findings(run, document));
        assertFalse(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_EN_US"), identifiers.toString());
    }

    @Test
    void returnsToEnglishAfterAPolishExampleAttachedToANumberedParagraph(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes.adoc";
        run.document(
            document, """
                = Test

                . The first paragraph states a rule.
                +
                [.bad-example]
                ====
                [.lang-pl]
                Najemca płaci czynsz do dziesiątego dnia miesiąca.
                ====
                . The second paragraph states another rule about names.
                """
        );
        List<String> identifiers = identifiers(MarkedLanguageCommandTest.findings(run, document));
        assertFalse(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"), identifiers.toString());
    }

    private static List<String> identifiers(List<JsonNode> found) {
        return found.stream().map(finding -> finding.get(RULE_FIELD).asString()).toList();
    }
}
