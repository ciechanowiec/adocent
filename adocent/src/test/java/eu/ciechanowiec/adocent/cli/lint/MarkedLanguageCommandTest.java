package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/**
 * Whole marked paragraphs use their language's checks without changing the document language.
 */
class MarkedLanguageCommandTest {

    private static final String DOCUMENT = "notes.pl.adoc";

    private static final String BAD
        = "The colour of the label was recognised by the team travelling to the theatre.";

    private static final String GOOD
        = "The color of the label was recognized by the team traveling to the theater.";

    private static final String AMERICAN = "English.AmericanSpelling";

    private static final String SPELLING = "LanguageTool.MORFOLOGIK_RULE_EN_US";

    private static final String CONSISTENT = "English.ConsistentSpelling";

    private static final String ARTICLE = "LanguageTool.EN_A_VS_AN";

    private static final String INLINE = "Markup.LanguageSpanSpelling";

    private static final String RULE_FIELD = "rule";

    private static final int NESTED_ENGLISH_LINE = 12;

    private static final String EXAMPLES = """
        = Test

        [.bad-example]
        ====
        [.lang-en]
        %s
        ====

        [.good-example]
        ====
        [.lang-en]
        %s
        ====
        """.formatted(BAD, GOOD);

    @Test
    void reportsOriginalEnglishRuleIdentitiesAtTheMarkedExample(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, EXAMPLES);
        List<JsonNode> found = findings(run, DOCUMENT);
        List<String> identifiers = identifiers(found);
        assertTrue(identifiers.containsAll(Set.of(AMERICAN, CONSISTENT)), identifiers.toString());
        assertFalse(identifiers.contains(SPELLING), identifiers.toString());
        assertFalse(identifiers.contains(INLINE));
        assertFalse(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"));
        assertTrue(
            found.stream().filter(
                finding -> Set.of(AMERICAN, CONSISTENT).contains(finding.get(RULE_FIELD).asString())
            ).allMatch(
                finding -> DOCUMENT.equals(finding.get("path").asString()) && finding.get("line").asInt() == 6
            )
        );
    }

    @Test
    void acceptsTheOriginalEnglishSuppressionsInThePolishGuidelineExample(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String suppression = "// adocent-disable-next-line " + String.join(", ", AMERICAN, CONSISTENT);
        run.document(DOCUMENT, EXAMPLES.replace(BAD, suppression + "\n" + BAD));
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics() + outcome.output());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    @Test
    void reportsOtherEnglishMisspellingsUnderTheEnglishSpellingRule(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Test\n\n[.lang-en]\nThe label lists the writting team.\n");
        List<String> identifiers = identifiers(findings(run, DOCUMENT));
        assertTrue(identifiers.contains(SPELLING), identifiers.toString());
        assertFalse(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"));
    }

    @Test
    void acceptsTheCorrectEnglishExamplesWithoutSuppressions(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, EXAMPLES.replace(BAD, GOOD));
        assertEquals(List.of(), findings(run, DOCUMENT));
    }

    @Test
    void reportsOriginalPolishSpellingRulesInAnEnglishDocument(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes.adoc";
        run.document(
            document,
            "= Test\n\n[.lang-pl]\nNajemca płaci czynsz do dziesiontego dnia miesiąca.\n"
        );
        List<String> identifiers = identifiers(findings(run, document));
        assertTrue(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"), identifiers.toString());
        assertFalse(identifiers.contains(INLINE));
        assertFalse(identifiers.contains(SPELLING));
    }

    @Test
    void checksEnglishGrammarOnlyForWholeMarkedParagraphs(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Test\n\n[.lang-en]\nThe report lists a apple.\n");
        assertTrue(identifiers(findings(run, DOCUMENT)).contains(ARTICLE));
        run.document(DOCUMENT, "= Test\n\nEtykieta: [.lang-en]#a apple#.\n");
        assertFalse(identifiers(findings(run, DOCUMENT)).contains(ARTICLE));
    }

    @Test
    void appliesTheMarkedLanguagesRuleOverrides(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Test\n\n[.lang-en]\nThe report lists a apple.\n");
        assertTrue(identifiers(findings(run, DOCUMENT)).contains(ARTICLE));
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES
                + "languages:\n  en:\n    rules:\n      " + ARTICLE + ": off\n"
        );
        assertFalse(identifiers(findings(run, DOCUMENT)).contains(ARTICLE));
    }

    @Test
    void retainsInlineSpellingUnderItsExistingIdentity(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Test\n\nEtykieta: [.lang-en]#Payment Datse#.\n");
        List<String> identifiers = identifiers(findings(run, DOCUMENT));
        assertTrue(identifiers.contains(INLINE), identifiers.toString());
        assertFalse(identifiers.contains(SPELLING));
    }

    @Test
    void preservesNestedInlineLanguageSpelling(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Test\n\n[.lang-en]\nThe label says [.lang-pl]#dziesiontego#.\n");
        List<String> identifiers = identifiers(findings(run, DOCUMENT));
        assertTrue(identifiers.contains(INLINE), identifiers.toString());
        assertFalse(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"));
        assertFalse(identifiers.contains(SPELLING));
    }

    @Test
    void checksParagraphsMarkedWithTheDocumentsOwnLanguage(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes.adoc";
        run.document(document, "= Test\n\n[.lang-en]\nThe report lists a apple.\n");
        assertTrue(identifiers(findings(run, document)).contains(ARTICLE));
    }

    @Test
    void leavesQuotedAndLiteralWordingProtected(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(
            DOCUMENT, """
                = Test

                [.lang-en]
                [quote]
                ____
                The colour of the label was recognised by the team.
                ____

                [.lang-en]
                [source,text]
                ----
                The report lists a apple.
                ----
                """
        );
        List<String> identifiers = identifiers(findings(run, DOCUMENT));
        assertFalse(identifiers.contains(AMERICAN), identifiers.toString());
        assertFalse(identifiers.contains(SPELLING), identifiers.toString());
        assertFalse(identifiers.contains(ARTICLE), identifiers.toString());
        assertFalse(identifiers.contains(INLINE), identifiers.toString());
    }

    @Test
    void retainsUnknownLanguageProtection(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Test\n\n[.lang-fr]\nThe report lists a apple.\n");
        List<String> identifiers = identifiers(findings(run, DOCUMENT));
        assertFalse(identifiers.contains(ARTICLE));
        assertFalse(identifiers.contains(SPELLING));
        assertFalse(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"));
    }

    @Test
    void routesSharedTextRulesUsingEachParagraphsSettings(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES + """
                languages:
                  pl:
                    rules:
                      Prose.Exclamation: off
                  en:
                    rules:
                      Prose.Exclamation: on
                """
        );
        run.document(
            DOCUMENT, """
                = Test

                Brama jest otwarta!

                [.lang-en]
                ====
                The gate is open!
                ====
                """
        );
        List<JsonNode> exclamations = findings(run, DOCUMENT).stream()
            .filter(finding -> "Prose.Exclamation".equals(finding.get(RULE_FIELD).asString()))
            .toList();
        assertEquals(1, exclamations.size());
        assertEquals(7, exclamations.getFirst().get("line").asInt());
    }

    @Test
    void appliesDateSettingsOnceInTheParagraphsLanguage(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES
                + "languages:\n  pl:\n    rules:\n      Convention.DateFormat: off\n"
        );
        run.document(DOCUMENT, "= Test\n\n[.lang-en]\nThe hearing starts on 2026-05-19.\n");
        List<JsonNode> dates = findings(run, DOCUMENT).stream()
            .filter(finding -> "Convention.DateFormat".equals(finding.get(RULE_FIELD).asString())).toList();
        assertEquals(1, dates.size());
        assertTrue(dates.getFirst().get("message").asString().contains("English"));
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES
                + "languages:\n  en:\n    rules:\n      Convention.DateFormat: off\n"
        );
        assertFalse(identifiers(findings(run, DOCUMENT)).contains("Convention.DateFormat"));
    }

    @Test
    void usesMarkedLanguageReadabilityLimits(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES + """
                languages:
                  en:
                    rules:
                      Readability.SentenceLength:
                        maxWords: 3
                  pl:
                    rules:
                      Readability.SentenceLength:
                        maxWords: 20
                """
        );
        run.document(DOCUMENT, "= Test\n\n[.lang-en]\nThe gate stays open.\n");
        List<JsonNode> lengths = findings(run, DOCUMENT).stream()
            .filter(finding -> "Readability.SentenceLength".equals(finding.get(RULE_FIELD).asString())).toList();
        assertEquals(1, lengths.size());
        assertTrue(lengths.getFirst().get("message").asString().contains("cap of 3"));
    }

    @Test
    void keepsDocumentStructureUnderTheDocumentLanguage(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES + """
                languages:
                  en:
                    rules:
                      Structure.HeadingLength:
                        maxWords: 1
                  pl:
                    rules:
                      Structure.HeadingLength:
                        maxWords: 8
                """
        );
        run.document(DOCUMENT, "= Dwa zwykłe słowa\n\n[.lang-en]\nThe cat sleeps.\n");
        assertFalse(identifiers(findings(run, DOCUMENT)).contains("Structure.HeadingLength"));
    }

    @Test
    void restoresTheOuterLanguageAfterANestedMarkedBlock(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(
            DOCUMENT, """
                = Test

                [.lang-en]
                ====
                The cat sleeps.

                [.lang-pl]
                --
                Najemca płaci czynsz do dziesiontego dnia miesiąca.
                --

                The report lists a apple.
                ====
                """
        );
        List<JsonNode> found = findings(run, DOCUMENT);
        List<String> identifiers = identifiers(found);
        assertTrue(identifiers.contains(ARTICLE), identifiers.toString());
        assertTrue(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_PL_PL"), identifiers.toString());
        assertFalse(identifiers.contains(INLINE), identifiers.toString());
        assertEquals(
            NESTED_ENGLISH_LINE, found.stream().filter(finding -> ARTICLE.equals(finding.get(RULE_FIELD).asString()))
                .findFirst().orElseThrow().get("line").asInt()
        );
    }

    @Test
    void keepsUnmarkedCaptionsInTheDocumentLanguagePass(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes.adoc";
        run.document(
            document, """
                = Test

                .Incorrect writting
                [source,text]
                ----
                sample
                ----

                [.lang-pl]
                Brama jest otwarta.
                """
        );
        assertTrue(
            findings(run, document).stream().anyMatch(
                finding -> SPELLING.equals(finding.get(RULE_FIELD).asString())
                    && finding.get("line").asInt() == 3
            )
        );
    }

    static List<JsonNode> findings(CommandRun run, String document) {
        Outcome outcome = run.perform("lint", document, "--json");
        assertTrue(
            outcome.code() == ExitCode.COMPLETED || outcome.code() == ExitCode.ERROR_FINDINGS,
            outcome.diagnostics()
        );
        return LintAnswer.parsed(outcome).valueStream().toList();
    }

    private static List<String> identifiers(List<JsonNode> findings) {
        return findings.stream().map(finding -> finding.get(RULE_FIELD).asString()).toList();
    }
}
