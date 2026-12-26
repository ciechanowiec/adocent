package eu.ciechanowiec.adocent.cli.wording;

import static eu.ciechanowiec.adocent.cli.lint.CommandJson.assertPolishRule;
import static eu.ciechanowiec.adocent.cli.lint.CommandJson.assertSchema;
import static eu.ciechanowiec.adocent.cli.lint.CommandJson.matching;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

class DateLeadInCommandTest {

    private static final int DESCRIPTION_LINE = 18;

    private static final int TITLE_LINE = 17;

    private static final String JSON = "--json";

    private static final String RULE = "Polish.DateLeadIn";

    private static final String PHRASE = "z dnia 3 czerwca 2020 r.";

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksSourceFieldsOnlyInTheirOriginalLanguageWhileRoutingParagraphs(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(
            document, "= Dokument\n\n" + PHRASE + "\n\n[.lang-en]\n" + PHRASE
                + "\n\n[.lang-pl]\n" + PHRASE + "\n\n[bibliography]\n== Źródła\n\n"
                + ". [[akt,Ustawa]]_Ustawa_\n+\n[horizontal.source-fields]\nTytuł:: Ustawa " + PHRASE
                + "\nOpis:: " + PHRASE + "\n"
        );
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        List<JsonNode> found = matching(answer, RULE);
        assertEquals(
            language == Language.POLISH ? List.of(3, 9, TITLE_LINE, DESCRIPTION_LINE) : List.of(9), found.stream()
                .map(finding -> finding.get("line").asInt()).toList(), found.toString()
        );
        assertTrue(found.stream().allMatch(finding -> "error".equals(finding.get("severity").asString())));
        assertPolishRule(run, RULE);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void retainsMetadataLanguageWithAlternateLabelsAndIncludedFields(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(document, "= Notes\n\ninclude::fields.adoc[]\n\n[.lang-pl]\n" + PHRASE + "\n");
        run.document(
            "fields.adoc", "[bibliography]\n== Sources\n\n. [[report,Report]]_Report_\n+\n"
                + "[horizontal.source-fields]\nTitle:: Report " + PHRASE + "\nOpis:: " + PHRASE
                + "\nEditor:: `" + PHRASE + "`\nDescription:: \"" + PHRASE + "\"\n"
        );
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        List<JsonNode> fields = matching(answer, RULE).stream()
            .filter(finding -> "fields.adoc".equals(finding.get("path").asString())).toList();
        assertEquals(language == Language.POLISH ? 2 : 0, fields.size(), fields.toString());
        assertEquals(language == Language.POLISH ? 3 : 1, matching(answer, RULE).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksAuthoredInlineLanguageMarksCellsAndNotes(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(
            document, "= Notes\n\n[.lang-en]#" + PHRASE + "# i [.lang-pl]#" + PHRASE + "#.\n\n"
                + "|===\n|" + PHRASE + " footnote:[" + PHRASE + "]\n|===\n"
        );
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        assertEquals(language == Language.POLISH ? 4 : 0, matching(answer, RULE).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesNumericDateNotationToTheExistingSharedRule(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(document, "= Notes\n\nDokument z dnia 3.06.2020 r.\n");
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        assertEquals(language == Language.POLISH ? 1 : 0, matching(answer, RULE).size());
        assertEquals(1, matching(answer, "Convention.DateFormat").size());
    }

    @Test
    void vocabularyAndDefinedNamesDoNotWaiveTheRuleAndTheRuleCanBeDisabled(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(".adocent/vocabulary.txt", "Ustawa " + PHRASE + "\n");
        run.document("notes.pl.adoc", "= Dokument\n\nUstawa " + PHRASE + " (Ustawa) obowiązuje.\n");
        assertEquals(
            1, matching(assertSchema(run.perform("lint", "notes.pl.adoc", JSON), "lint-output"), RULE).size()
        );
        run.configured("rules:\n  Polish.DateLeadIn: off\n" + CommandRun.FRAGMENT_RULES);
        assertEquals(
            List.of(), matching(assertSchema(run.perform("lint", "notes.pl.adoc", JSON), "lint-output"), RULE)
        );
    }
}
