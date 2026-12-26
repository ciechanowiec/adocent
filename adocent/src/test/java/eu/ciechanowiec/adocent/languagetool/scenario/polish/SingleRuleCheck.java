package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.languagetool.RuleSetCheck;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * The LanguageTool findings of one rule per language, raised against a one-paragraph document.
 *
 * @param root    the repository the document is written into
 * @param title   the title of the document, which also names its file
 * @param polish  the rule whose findings are read from a Polish document
 * @param english the rule whose findings are read from an English document
 */
public record SingleRuleCheck(Path root, String title, String polish, String english) {

    /**
     * Writes the paragraph into a document of the language and reads the findings of its rule.
     *
     * @param language the language of the document
     * @param body     the paragraph
     * @return the findings of the rule of the language
     */
    public List<LanguageToolFinding> findings(Language language, String body) {
        return new RuleSetCheck(this.root(), this.title(), Set.of(this.polish()), Set.of(this.english()))
            .findings(language, body);
    }

    /**
     * Asserts that the paragraph raises one finding, spanning exactly the rejected wording.
     *
     * @param language the language of the document
     * @param body     the paragraph
     * @param rejected the wording the finding spans
     */
    public void assertSingleAt(Language language, String body, String rejected) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
    }
}
