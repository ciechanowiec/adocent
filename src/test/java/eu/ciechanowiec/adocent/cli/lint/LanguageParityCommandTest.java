package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/**
 * The current CLI applies shared rule settings and language boundaries symmetrically.
 */
class LanguageParityCommandTest {

    private static final String RULE = "Terminology.RASSyndrome";

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksTheFilenameSelectedLanguageAndItsOverride(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = document(language);
        run.document(document, "= Example\n\n" + redundantAcronym(language) + "\n");
        List<JsonNode> findings = selected(run, document);
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().required("line").asInt());
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES + "languages:\n  " + language.label()
                + ":\n    rules:\n      " + RULE + ": off\n"
        );
        assertEquals(List.of(), selected(run, document));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void appliesTheParagraphLanguageInsideTheOtherDocumentLanguage(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = document(other(language));
        run.document(document, "= Example\n\n[.lang-" + language.label() + "]\n" + redundantAcronym(language) + "\n");
        assertEquals(1, selected(run, document).size());
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES + "languages:\n  " + language.label()
                + ":\n    rules:\n      " + RULE + ": off\n"
        );
        assertEquals(List.of(), selected(run, document));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesInlineOtherLanguageWordingToItsDocumentedChecks(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = document(other(language));
        run.document(
            document, "= Example\n\nLabel: [.lang-" + language.label() + "]#" + redundantAcronym(language) + "#\n"
        );
        assertEquals(List.of(), selected(run, document));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void honorsTheSameNarrowSuppressionInBothLanguages(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = document(language);
        run.document(
            document, "= Example\n\n// adocent-disable-next-line " + RULE + "\n"
                + redundantAcronym(language) + "\n\n" + redundantAcronym(language) + "\n"
        );
        List<JsonNode> findings = selected(run, document);
        assertEquals(1, findings.size());
        assertEquals(6, findings.getFirst().required("line").asInt());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesLiteralAndQuotedEvidenceInBothLanguages(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = document(language);
        run.document(
            document, "= Example\n\n[source,text]\n----\n" + redundantAcronym(language)
                + "\n----\n\n[quote]\n____\n" + redundantAcronym(language) + "\n____\n"
        );
        assertEquals(List.of(), selected(run, document));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksTheNewPolishAgreementRuleOnlyInPolishPassages(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = document(language);
        run.document(document, "= Example\n\n[.lang-pl]\nRaporty jest gotowe.\n");
        List<JsonNode> found = LintAnswer.parsed(run.perform("lint", document, "--json")).valueStream().toList();
        assertTrue(
            found.stream().anyMatch(
                finding -> "Polish.SubjectVerbAgreement".equals(finding.required("rule").asString())
            )
        );
        run.document(document, "= Example\n\n[.lang-en]\nThe reports are ready.\n");
        assertFalse(
            LintAnswer.parsed(run.perform("lint", document, "--json")).valueStream()
                .anyMatch(finding -> "Polish.SubjectVerbAgreement".equals(finding.required("rule").asString()))
        );
    }

    private static List<JsonNode> selected(CommandRun run, String document) {
        return LintAnswer.parsed(run.perform("lint", document, "--json")).valueStream()
            .filter(finding -> RULE.equals(finding.required("rule").asString())).toList();
    }

    private static String redundantAcronym(Language language) {
        return language == Language.ENGLISH ? "Enter the PIN number." : "Wprowadź numer PIN.";
    }

    private static String document(Language language) {
        return "notes." + language.label() + ".adoc";
    }

    private static Language other(Language language) {
        return language == Language.ENGLISH ? Language.POLISH : Language.ENGLISH;
    }
}
