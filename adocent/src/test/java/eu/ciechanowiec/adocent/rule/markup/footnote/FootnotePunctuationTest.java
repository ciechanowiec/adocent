package eu.ciechanowiec.adocent.rule.markup.footnote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Citation records and ordinary sentences have different valid endings.
 */
class FootnotePunctuationTest {

    private static final String ORDINARY
        = "Ordinary footnote text must end with a period, question mark, or exclamation mark";

    private static final String CITATION
        = "Citation footnote text must end with a period after its last source item";

    private static final String QUESTION
        = "Ordinary footnote ends its final question with a period, where the question requires a question mark";

    private static final String OPENING_QUOTE = Character.toString(0x201C);

    private static final String EN_DASH = Character.toString(0x2013);

    private static final String EM_DASH = Character.toString(0x2014);

    private static final String CLOSING_QUOTE = Character.toString(0x201D);

    private static final String OPENING_GUILLEMET = Character.toString(0x00AB);

    private static final String CLOSING_GUILLEMET = Character.toString(0x00BB);

    @ParameterizedTest
    @MethodSource("quotedSentences")
    void acceptsPunctuationBeforeClosingQuotationMarks(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, macro(body), Language.ENGLISH));
    }

    private static List<String> quotedSentences() {
        return List.of(
            "The clerk asked %sIs the hall open?%s".formatted(OPENING_QUOTE, CLOSING_QUOTE),
            "The clerk wrote %sReady!%s".formatted(OPENING_GUILLEMET, CLOSING_GUILLEMET)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The count includes the speakers.", "Does the count include the speakers?", "Keep the exit clear!",
            "The count includes the speakers.   ", "The clerk asked, \"Is the hall open?\"",
            "The clerk wrote 'Ready.'",
            "_Is the hall open?_", "*Keep the exit clear!*",
            "**Keep the exit clear!**", "The command prints `Ready.`", "\"+Keep the exit clear!+\"",
            "Read https://example.invalid/visit[the opening hours.]",
            "Read https://example.invalid/visit[the opening hours.^]",
            "See xref:details[the answer?]", "The label is [ready.\\]",
            "See <<policy>>?", "Inferred from: published observations?"
        }
    )
    void acceptsOrdinarySentenceEndings(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, macro(body), Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The count includes the speakers", "The count includes the speakers,",
            "The count includes the speakers:", "The count includes the speakers;",
            "Is the hall open? The notice does not say", "The clerk asked, \"Is the hall open\"",
            "_Is the hall open_", "Read https://example.invalid/visit[the opening hours]",
            "The label is [ready\\]", " ", "\t"
        }
    )
    void rejectsUnfinishedOrdinaryText(String body, @TempDir Path root) {
        assertEquals(
            List.of(ORDINARY),
            findings(root, macro(body), Language.ENGLISH).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<<report>>, p. 2: \"+The hall holds 100 people.+\".",
            "  <<report>>, p. 2: \"+The hall holds 100 people.+\". ",
            "Inferred from: <<report>>, p. 2: \"+The hall holds 100 people.+\".",
            "Inferred from:  <<report>>, p. 2: \"+Is the hall open?+\"; <<notice>>, p. 1: \"+Yes!+\".",
            "<<floor-plan>>, Figure 2.",
            "<<report>>, p. 2: \"+The label reads [open\\].+\"."
        }
    )
    void acceptsOnlyThePeriodAfterTheFinalSourceItem(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, macro(body), Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<<report>>, p. 2: \"+The hall holds 100 people.+\"",
            "<<report>>, p. 2: \"+The hall holds 100 people.+\"?",
            "<<report>>, p. 2: \"+The hall holds 100 people.+\"!",
            "Inferred from: <<report>>, p. 2: \"+The hall holds 100 people.+\"",
            "Inferred from: <<report>>, p. 2: \"+Is the hall open?+\"; <<notice>>, p. 1: \"+Yes!+\"",
            "<<report>>, p. 2: \"+The label reads [open\\].+\""
        }
    )
    void rejectsCitationsWithoutTheirFinalPeriod(String body, @TempDir Path root) {
        assertEquals(
            List.of(CITATION),
            findings(root, macro(body), Language.ENGLISH).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Does the estimate include installation.", "Is the hall open on Sunday.",
            "The board met. Did the team approve the plan.", "Are you ready.", "Was the plan approved.",
            "Do you keep the receipts.", "Is it open.", "Is a permit required.",
            "Does the estimate include\ninstallation.", "Czy kosztorys obejmuje montaż.",
            "Sala jest duża. Czy sala jest\notwarta w niedzielę.  "
        }
    )
    void rejectsADirectQuestionEndingWithAPeriod(String body, @TempDir Path root) {
        assertEquals(
            List.of(QUESTION),
            findings(root, macro(body), Language.ENGLISH).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Do not block the exit.", "Have the files ready by Monday.", "Do the exercises first.", "Do it now.",
            "Had the team known, the plan would differ.", "Were the price lower, the team would buy.",
            "Should the delivery fail, call the office.", "Could you send the report.", "Will you close the door.",
            "Is the hall open? The notice does not say so.", "Isolation is required.", "Czyste wyjście jest wymagane.",
            "Czy to w dzień, czy w nocy, wyjście pozostaje wolne.", "Does the count include 2.5 hours.",
            "\"Is the hall open.\"", "_Is the hall open._", "The clerk asked whether the hall is open.",
            "Is the hall open!", "does the estimate include installation."
        }
    )
    void leavesOtherSentenceFormsUnjudged(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, macro(body), Language.ENGLISH));
    }

    @ParameterizedTest
    @MethodSource("dashedQuestions")
    void leavesAQuestionHoldingADashUnjudged(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, macro(body), Language.POLISH));
    }

    private static List<String> dashedQuestions() {
        return List.of(
            "Czy przyjdzie - tego nie wiem.", "Czy przyjdzie %s tego nie wiem.".formatted(EN_DASH),
            "Czy przyjdzie%stego nie wiem.".formatted(EM_DASH), "Is the hall open - the notice does not say."
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Czy przyjdzie jutro.", "Czy przyjdzie z Wrocławia-Leśnicy.", "Is the hall-way open."})
    void reportsTheSameQuestionsWithoutADash(String body, @TempDir Path root) {
        assertEquals(
            List.of("Zakończ ostatnie pytanie zwykłego przypisu znakiem zapytania zamiast kropki"),
            findings(root, macro(body), Language.POLISH).stream().map(Finding::message).toList()
        );
    }

    @Test
    void judgesNoCitationByItsQuestionForm(@TempDir Path root) {
        String prose = "The count is cited.footnote:[<<report>>, p. 2: \"+Is the hall open.+\".]";
        assertEquals(List.of(), findings(root, prose, Language.ENGLISH));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void judgesQuestionFormsInBothLanguages(Language language, @TempDir Path root) {
        String prose = """
            The estimate is stated.footnote:[Does the estimate include installation.]
            Kosztorys jest podany.footnote:[Czy kosztorys obejmuje montaż.]
            """;
        assertEquals(
            Collections.nCopies(2, WordingCatalog.carried().text(MarkupTextMessage.FOOTNOTE_QUESTION, language)),
            findings(root, prose, language).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void appliesTheSameDistinctionInBothLanguages(Language language, @TempDir Path root) {
        String prose = """
            The count is stated.footnote:[Czy liczba obejmuje mówców?]
            The exit is marked.footnote:[Nie blokuj wyjścia!]
            The count is stated.footnote:[Does the count include the speakers?]
            The exit is marked.footnote:[Keep the exit clear!]
            The count is cited.footnote:[<<report>>, p. 2: "+The hall holds 100 people.+"?]
            The count is cited.footnote:[<<report>>, s. 2: "+Sala mieści 100 osób.+"?]
            """;
        assertEquals(
            Collections.nCopies(2, WordingCatalog.carried().text(MarkupTextMessage.CITATION_FOOTNOTE_END, language)),
            findings(root, prose, language).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The same note applies.footnote:earlier[]",
            "The note is unfinished.footnote:[No closing bracket",
            "// The note is an example.footnote:[No ending]",
            "`footnote:[No ending]`",
            "----\nThe note is an example.footnote:[No ending]\n----",
            "....\nThe note is an example.footnote:[No ending]\n...."
        }
    )
    void preservesExclusions(String prose, @TempDir Path root) {
        assertEquals(List.of(), findings(root, prose, Language.ENGLISH));
    }

    @Test
    @SneakyThrows
    void reportsBothIncludedMacrosAtTheirOriginalColumns(@TempDir Path root) {
        String prose = "A claim.footnote:[Missing ending] Another claim.footnote:[<<report>>, p. 2?]";
        Path included = Path.of("notes.adoc");
        Files.writeString(root.resolve(included), prose + "\n");
        List<Finding> found = findings(root, "include::notes.adoc[]", Language.ENGLISH);
        assertEquals(List.of(ORDINARY, CITATION), found.stream().map(Finding::message).toList());
        assertEquals(included, found.getFirst().span().path());
        assertEquals(included, found.getLast().span().path());
        assertEquals(1, found.getFirst().span().startLine());
        assertEquals(1, found.getLast().span().startLine());
        assertEquals(prose.indexOf("footnote:") + 1, found.getFirst().span().startColumn());
        assertEquals(prose.lastIndexOf("footnote:") + 1, found.getLast().span().startColumn());
    }

    @Test
    void readsClosingMarksOfAnyNumberAfterTheFinalPunctuation(@TempDir Path root) {
        String marks = "'".repeat(100_000);
        assertEquals(List.of(), findings(root, macro("The hall is ready." + marks), Language.ENGLISH));
        assertEquals(
            List.of(ORDINARY),
            findings(root, macro("The hall is ready." + marks + "x"), Language.ENGLISH).stream().map(Finding::message)
                .toList()
        );
    }

    private static String macro(String body) {
        return "The notice explains the decision.footnote:[" + body + "]";
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String prose, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(
            input, "= Footnote Examples\n\n" + prose + "\n\n" + """
                [[sources]]
                == Sources

                . [[report,Report]]_Report_
                [horizontal.source-fields]
                Type:: Report

                . [[notice,Notice]]_Notice_
                [horizontal.source-fields]
                Type:: Report

                . [[floor-plan,Floor plan]]_Floor plan_
                [horizontal.source-fields]
                Type:: Image
                """
        );
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        return new FootnotePunctuation().findings(document);
    }
}
