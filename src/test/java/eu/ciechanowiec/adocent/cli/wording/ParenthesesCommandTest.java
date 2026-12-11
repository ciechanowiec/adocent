package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ParenthesesCommandTest {

    private static final String ENGLISH = "en";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Prose.ParentheticalInformation";

    private static final String ADVICE
        = "Write the ordinary parenthetical information as a separate sentence if it matters, "
            + "or omit it if unnecessary";

    private static final String ASIDE = "The library (which holds the archive) lends the books.";

    private static final String FUNCTION = "The function f(s) returns the square of s.";

    private static final String APPLICATION = "include::application.adoc[]";

    private static final String NATIVE = """
        . The function
        include::application.adoc[]
        returns the square of s.

        . The label contains one or more copies of the letter f. The
        include::application.adoc[]
        in the label can be uppercase.""";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            ASIDE,
            "The technician (who inspects the valve) records the pressure.",
            "The library (which held the archive) lent the books.",
            "The library (which doesn't hold the archive) lends the books.",
            "The library (which holds the archive) doesn't lend the books."
        }
    )
    void rejectsCompleteOrdinaryAsidesWithoutJudgingTheirImportance(String sentence) {
        List<JsonNode> findings = findings(prepared(sentence));
        assertEquals(List.of(RULE), EnglishDescription.rules(findings));
        assertFinding(findings.getFirst(), sentence, "(", ADVICE);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The library holds the archive. It lends the books.",
            "The library lends the books.",
            "The central control unit (CCU) runs the program.",
            "The function `f(x)` returns the sum.",
            "The function stem:[f(x)] returns the sum.",
            "The value (x + 1) is positive.",
            "The condition grammar puts each proposition in parentheses. "
                + "The gate opens when (the pressure falls) and the valve closes.",
            "[quote]\n____\nThe library (which holds the archive) lends the books.\n____",
            "The library `(which holds the archive)` lends the books.",
            "The library (which holds `an old map and` the archive) lends the books.",
            "The library (which holds the archive) lends `the maps before` the books."
        }
    )
    void preservesAlternativesAndEstablishedNotationOrProtection(String sentence) {
        assertEquals(List.of(), findings(prepared(sentence)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The library (which holds the archive) makes the collection available.",
            "The library (which holding the archive) lends the books.",
            "The library (which holds the archive) lending the books.",
            "The library lends the books (the archive holds the maps).",
            "The grant doesn't cover wages or travel. It pays for laboratory equipment.",
            "The grant pays for laboratory equipment. It doesn't cover wages or travel.",
            "The grant doesn't cover wages but pays for laboratory equipment.",
            "The grant finances laboratory work. The grant doesn't cover wages but pays for laboratory equipment.",
            "The grant doesn't cover wages but the contract pays for laboratory equipment.",
            "The grant doesn't cover wages and lacks funds for laboratory equipment.",
            "If the budget is cut, the grant doesn't cover wages but pays for laboratory equipment."
        }
    )
    void leavesOtherSyntaxAndPriorConceptAccountsUnclassified(String sentence) {
        assertEquals(List.of(), findings(prepared(sentence)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The annual membership (CHF 60) includes entry to exhibitions.|24",
            "Parentheses denote a negative balance. The account reports (CHF 60).|61"
        }
    )
    void retainsTheSeparateExpansionDutyForTheCurrencyToken(String sentence, int column) {
        List<JsonNode> findings = findings(prepared(sentence));
        assertEquals(List.of("Terminology.Acronyms"), EnglishDescription.rules(findings));
        assertFinding(
            findings.getFirst(), sentence, "CHF",
            "'CHF' is used before the document expands it; write its full name followed by '(CHF)'"
        );
        assertEquals(column, findings.getFirst().get("column").asInt());
    }

    @Test
    void retainsTheIndependentUnpairedSymbolError() {
        String sentence = "The library (which holds the archive lends the books.";
        List<JsonNode> findings = findings(prepared(sentence));
        assertEquals(List.of("LanguageTool.EN_UNPAIRED_BRACKETS"), EnglishDescription.rules(findings));
        assertFinding(findings.getFirst(), sentence, "(", "Unpaired symbol: ')' seems to be missing");
    }

    @Test
    @SneakyThrows
    void protectsTheDeclaredWholeNameAndRestoresTheOrdinaryAside() {
        CommandRun run = prepared(ASIDE);
        List<JsonNode> original = findings(run);
        assertEquals(List.of(RULE), EnglishDescription.rules(original));
        Path vocabulary = this.root.resolve(".adocent/vocabulary.txt");
        String names = Files.readString(vocabulary);
        Files.writeString(vocabulary, names + "library (which holds the archive)\n");
        assertEquals(List.of(), findings(run));
        Files.writeString(vocabulary, names);
        assertEquals(original, findings(run));
    }

    @Test
    @SneakyThrows
    void retainsTheWholeNativeHostAcrossWrappingAndRepeatedIncludeContexts() {
        String wording = """
            . The library
            include::aside.adoc[]
            lends the books.

            . The library `formerly`
            include::aside.adoc[]
            lends the books.""";
        String aside = "(which holds\nthe archive)";
        CommandRun run = prepared(wording);
        Path input = this.root.resolve("bibliography/aside.adoc");
        Files.writeString(input, aside + "\n");
        SentenceProject.configured(run, ENGLISH, wording.replace("include::aside.adoc[]", aside));
        List<BodyParagraph> bodies = bodies("which holds");
        assertEquals(2, bodies.size());
        assertTrue(bodies.getFirst().position() < bodies.getLast().position());
        List<JsonNode> original = findings(run);
        assertEquals(List.of(RULE), EnglishDescription.rules(original));
        assertEquals("bibliography/aside.adoc", original.getFirst().get("path").asString());
        assertEquals(1, original.getFirst().get("line").asInt());
        assertEquals(1, original.getFirst().get("column").asInt());
        assertEquals("error", original.getFirst().get("severity").asString());
        assertEquals(ADVICE, original.getFirst().get("message").asString());
        String absent = wording.replace("\ninclude::aside.adoc[]\n", " ");
        Path entry = this.root.resolve(INCLUDED);
        String saved = Files.readString(entry);
        Files.writeString(entry, saved.replace(wording, absent));
        SentenceProject.configured(run, ENGLISH, absent);
        assertEquals(List.of(), findings(run));
        Files.writeString(entry, saved);
        SentenceProject.configured(run, ENGLISH, wording.replace("include::aside.adoc[]", aside));
        assertEquals(original, findings(run));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            FUNCTION,
            "The function g(s) returns s.",
            "The value of t is fixed. The function f(s) returns the square of t.",
            "The function f(s) returns\nthe square of s.",
            "The function `f(s)` returns the square of s.",
            "The function f(s) returns the square of t for the reader."
        }
    )
    void preservesTheExplicitFunctionRoleWithoutValidatingItsMathematics(String sentence) {
        assertEquals(List.of(), findings(prepared(sentence)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The user(s) can read the file.|5",
            "The function user(s) must select remains available.|14",
            "The function f(s) returns the square of s for the user(s).|51",
            "The function f(s) returns the square of s. The user(s) can read the result.|48",
            "The function `f(s)` returns the square of s for the user(s).|53"
        }
    )
    void excludesOnlyTheActualApplicationAndPreservesOrdinaryOptionalPlurals(String sentence, int column) {
        List<JsonNode> findings = findings(prepared(sentence));
        assertEquals(List.of("Convention.OptionalPlurals"), EnglishDescription.rules(findings));
        assertFinding(findings.getFirst(), sentence, "user(s)", "'user(s)' writes the plural ending in parentheses");
        assertEquals(column, findings.getFirst().get("column").asInt());
    }

    @Test
    @SneakyThrows
    void keepsTheTwoRolesOfOnePhysicalTokenSeparateAndRestoresTheOrdinaryRole() {
        CommandRun run = prepared(NATIVE);
        Files.writeString(this.root.resolve("bibliography/application.adoc"), "f(s)\n");
        SentenceProject.configured(run, ENGLISH, NATIVE.replace(APPLICATION, "f(s)"));
        List<BodyParagraph> bodies = bodies("f(s)");
        assertEquals(2, bodies.size());
        assertTrue(bodies.getFirst().position() < bodies.getLast().position());
        assertTrue(bodies.getLast().paragraph().text().contains("copies of the letter"));
        List<JsonNode> original = findings(run);
        assertEquals(List.of("Convention.OptionalPlurals"), EnglishDescription.rules(original));
        JsonNode finding = original.getFirst();
        assertEquals("bibliography/application.adoc", finding.get("path").asString());
        assertEquals(1, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals("'f(s)' writes the plural ending in parentheses", finding.get("message").asString());
        String both = NATIVE.substring(0, NATIVE.indexOf("\n\n"))
            + "\n\n. The function\n" + APPLICATION + "\nreturns the square of t.";
        Path entry = this.root.resolve(INCLUDED);
        String saved = Files.readString(entry);
        Files.writeString(entry, saved.replace(NATIVE, both));
        SentenceProject.configured(run, ENGLISH, both.replace(APPLICATION, "f(s)"));
        assertEquals(List.of(), findings(run));
        Files.writeString(entry, saved);
        SentenceProject.configured(run, ENGLISH, NATIVE.replace(APPLICATION, "f(s)"));
        assertEquals(original, findings(run));
    }

    private CommandRun prepared(String wording) {
        return SentenceProject.prepared(this.root, ENGLISH, wording);
    }

    private static List<JsonNode> findings(CommandRun run) {
        return LintAnswer.findings(run, ENGLISH);
    }

    @SneakyThrows
    private List<BodyParagraph> bodies(String token) {
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(this.root.resolve(ArchivedSourceProject.document(ENGLISH))),
            Language.ENGLISH
        ).parsed();
        return document.facts().structure().references().paragraphs().stream()
            .filter(body -> body.paragraph().text().contains(token)).toList();
    }

    @SneakyThrows
    private void assertFinding(JsonNode finding, String sentence, String token, String message) {
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            Files.readString(this.root.resolve(INCLUDED)).lines().takeWhile(line -> !line.equals(sentence)).count() + 1,
            finding.get("line").asLong()
        );
        assertEquals(sentence.indexOf(token) + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(message, finding.get("message").asString());
    }
}
