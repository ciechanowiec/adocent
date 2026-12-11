package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Relative clauses preserve possible singular attachment without excusing plural-only antecedents.
 */
class RelativeAttachmentTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "NNS_THAT_AGREEMENT");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A path is a sequence of name steps that addresses an item.",
            "A report contains a series of test results that shows progress.",
            "A path is a sequence of name steps that address an item.",
            "The system has a collection of records that contains errors.",
            "A path is a sequence of xref:#names[name] steps that addresses an item."
        }
    )
    void preservesPossibleSingularAndPluralAttachments(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "He has tools that works for this model.",
            "He has the tools that works for this model.",
            "tools that works for this model.",
            "The systems hold series of test results that shows progress.",
            "The systems have sequences of name steps that addresses an item.",
            "A sequence uses name steps that addresses an item.",
            "The sequence ends. He has tools that works for this model."
        }
    )
    void retainsAgreementErrorsWithoutASingularAttachment(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
