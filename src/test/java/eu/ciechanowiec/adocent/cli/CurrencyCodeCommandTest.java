package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CurrencyCodeCommandTest {

    private static final int AUTHORS_LINE = 18;

    private static final int TITLE_LINE = 17;

    private static final String JSON = "--json";

    private static final String RULE = "Polish.CurrencyCode";

    private static final String ACRONYMS = "Terminology.Acronyms";

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsSourceFieldsInTheirOriginalLanguageWhileRoutingParagraphs(Language language, @TempDir Path root) {
        CommandRun run = LintCommandTest.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(
            document, """
                = Dokument

                PLN

                [.lang-en]
                PLN

                [.lang-pl]
                PLN

                [bibliography]
                == Źródła

                . [[raport,Raport]]_Raport_
                +
                [horizontal.source-fields]
                Tytuł:: Raport PLN
                Autorzy:: PLN
                """
        );
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        List<JsonNode> found = matching(answer, RULE);
        assertEquals(
            language == Language.POLISH ? List.of(3, 9, TITLE_LINE, AUTHORS_LINE) : List.of(9),
            found.stream().map(finding -> finding.get("line").asInt()).toList(), found.toString()
        );
        assertEquals(List.of(), matching(answer, ACRONYMS));
        assertTrue(found.stream().allMatch(finding -> finding.get("severity").asString().equals("error")));
        JsonNode rules = assertSchema(run.perform("rules", JSON), "rules-output");
        JsonNode rule = rules.valueStream().filter(item -> item.get("id").asString().equals(RULE))
            .findFirst().orElseThrow();
        assertTrue(rule.get("applicable").get("pl").asBoolean());
        assertFalse(rule.get("applicable").get("en").asBoolean());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksSourceFieldValuesAndPreservesQuotesAndTechnicalLiterals(Language language, @TempDir Path root) {
        CommandRun run = LintCommandTest.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        String title = language == Language.POLISH ? "Tytuł" : "Title";
        String editor = language == Language.POLISH ? "Redaktor" : "Editor";
        String volume = language == Language.POLISH ? "Tom" : "Volume";
        run.document(document, "= Notes\n\ninclude::fields.adoc[]\n");
        run.document(
            "fields.adoc", "[bibliography]\n== Sources\n\n. [[report,Report]]_Report_\n+\n"
                + "[horizontal.source-fields]\n" + title + ":: Report PLN\n"
                + editor + ":: PLN\n" + volume + ":: `PLN`\n"
                + "Description:: \"5000 PLN\" and https://example.org/PLN\n"
        );
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        List<JsonNode> found = matching(answer, RULE);
        assertEquals(language == Language.POLISH ? 2 : 0, found.size(), found.toString());
        assertTrue(found.stream().allMatch(finding -> finding.get("path").asString().equals("fields.adoc")));
        assertEquals(List.of(), matching(answer, ACRONYMS));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsTheFamiliarCodeInCellsWithoutAnExpansion(Language language, @TempDir Path root) {
        CommandRun run = LintCommandTest.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(document, "= Notes\n\n|===\n|PLN |5000 PLN\n|===\n");
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        assertEquals(List.of(), matching(answer, RULE));
        assertEquals(List.of(), matching(answer, ACRONYMS));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void inlineLanguageMarksDoNotWaiveTheDocumentCurrencyConvention(Language language, @TempDir Path root) {
        CommandRun run = LintCommandTest.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        run.document(document, "= Notes\n\nWaluta [.lang-en]#PLN# i [.lang-pl]#PLN#.\n");
        JsonNode answer = assertSchema(run.perform("lint", document, JSON), "lint-output");
        assertEquals(language == Language.POLISH ? 2 : 0, matching(answer, RULE).size());
        assertEquals(List.of(), matching(answer, ACRONYMS));
    }

    @Test
    void declaredVocabularyAndDefinedTermsDoNotWaiveTheCurrencyRule(@TempDir Path root) {
        CommandRun run = LintCommandTest.prepared(root);
        run.document(".adocent/vocabulary.txt", "PLN\nRaport PLN\n");
        run.document("notes.pl.adoc", "= Dokument\n\nPolska Liga Naukowa (PLN) działa. Raport PLN.\n");
        JsonNode answer = assertSchema(run.perform("lint", "notes.pl.adoc", JSON), "lint-output");
        assertEquals(2, matching(answer, RULE).size());
        assertEquals(List.of(), matching(answer, ACRONYMS));
        run.configured("rules:\n  Polish.CurrencyCode: off\n" + CommandRun.FRAGMENT_RULES);
        JsonNode disabled = assertSchema(run.perform("lint", "notes.pl.adoc", JSON), "lint-output");
        assertEquals(List.of(), matching(disabled, RULE));
    }

    private static List<JsonNode> matching(JsonNode answer, String rule) {
        return answer.get("findings").valueStream().filter(finding -> finding.get("rule").asString().equals(rule))
            .toList();
    }

    private static JsonNode assertSchema(Outcome outcome, String schema) {
        assertFalse(outcome.silentOnStandardOutput(), outcome.toString());
        JsonNode answer = JsonMapper.shared().readTree(outcome.output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/" + schema + ".schema.json").text()).validate(answer)
        );
        return answer;
    }
}
