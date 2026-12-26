package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.Outcome;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The effective registry of this project, read for both languages.
 *
 * <p>A rule that is switched on and applies to a language is a rule a document in that language is
 * read by, and that is what the registry has to answer for both languages rather than for the one a
 * document happens to be written in. The cross-reference rules are read here for the same reason:
 * there is no separate command for cross-references, so what checks them over the specification is
 * the lint run, and what decides the lint run applies them is this registry.
 */
class SpecificationRegistryTest {

    private static final String RULES = "rules";

    /*
     * The machine answer rather than the listing, because what this reads is which rules a lint
     * run executes in which language rather than the way a person is shown them.
     */
    private static final String JSON = "--json";

    private static final String ENGLISH = "en";

    private static final String POLISH = "pl";

    private static final Set<String> CROSS_REFERENCES = Set.of(
        "Markup.XrefTargets", "Markup.InternalReferences", "Markup.SelfReference",
        "Markup.ExplicitAnchors", "Markup.AnchorReferenceText"
    );

    @Test
    void answersBothLanguagesForEveryRuleOfTheEffectiveRegistry(@TempDir Path workspace) {
        Outcome completion = SpecificationRun.over(workspace).performed(RULES, JSON);
        assertTrue(completion.finished(), completion.written());
        RegistryReading read = new RegistryReading(completion.output());
        assertTrue(read.answers(Set.of(ENGLISH, POLISH)), completion.output());
        assertTrue(read.identifiers().containsAll(RegisteredRules.names()), completion.output());
    }

    @Test
    void runsTheCrossReferenceRulesOverTheSpecificationInBothLanguages(@TempDir Path workspace) {
        Outcome completion = SpecificationRun.over(workspace).performed(RULES, JSON);
        RegistryReading read = new RegistryReading(completion.output());
        assertTrue(read.running(ENGLISH).containsAll(CROSS_REFERENCES), completion.output());
        assertTrue(read.running(POLISH).containsAll(CROSS_REFERENCES), completion.output());
    }

    @Test
    void runsALanguageRuleForItsOwnLanguageAlone(@TempDir Path workspace) {
        Outcome completion = SpecificationRun.over(workspace).performed(RULES, JSON);
        RegistryReading read = new RegistryReading(completion.output());
        assertTrue(read.running(ENGLISH).contains("English.Contractions"), completion.output());
        assertTrue(read.running(POLISH).contains("Polish.BadWords"), completion.output());
        assertTrue(read.running(POLISH).stream().noneMatch(rule -> rule.startsWith("English.")));
        assertTrue(read.running(ENGLISH).stream().noneMatch(rule -> rule.startsWith("Polish.")));
    }
}
