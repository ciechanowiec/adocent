package eu.ciechanowiec.adocent.rule.structure.heading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native heading ownership, rendered identity and the bounded finite-clause boundary.
 */
class RealHeadingTest {

    private static final String LEVEL = "== ";

    private static final DeclarativeHeading RULE = new DeclarativeHeading(new Vocabulary(Set.of()));

    @ParameterizedTest
    @ValueSource(
        strings = {"Collection Is Weekly", "Weekly Collection Is Reliable", "The Required Report Is Ready",
            "*Collection* Is Weekly", "_Collection_ Is Weekly", "Collection *Is* Weekly", "Reports Are Ready",
            "Collection Was Weekly", "Reports Were Ready", "That Task Is Easy"}
    )
    void rejectsEstablishedEnglishCopularClauses(String heading, @TempDir Path root) {
        List<Finding> findings = RULE.findings(parsed(root, LEVEL + heading, Language.ENGLISH));
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains("finite clause"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"If you win your case", "If You Win Your Case", "Before you make a claim", "After you make a claim",
            "If you've already started a claim", "If you're having technical issues", "Unless you opt out",
            "Once you apply", "While you wait for a decision", "If the respondent does not pay",
            "After the storm passed", "If a payment can be late", "If it fails", "_If_ you win your case"}
    )
    void rejectsEnglishSubordinateClauses(String heading, @TempDir Path root) {
        List<Finding> findings = RULE.findings(parsed(root, LEVEL + heading, Language.ENGLISH));
        assertEquals(1, findings.size(), heading);
        assertTrue(findings.getFirst().message().contains("clause opening with"), findings.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"After an Earthquake", "Before the Meeting", "After the Last Update", "While Supplies Last",
            "If Statements", "Once-Only Payments", "Before You", "After It", "Iffy Claims", "Afterward",
            "Ifs and Buts", "When you can claim", "After the Annual Review"}
    )
    void preservesEnglishTopicsAfterASubordinatingWord(String heading, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, LEVEL + heading, Language.ENGLISH)), heading);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Jeśli masz dziecko", "Jeśli wygrasz sprawę", "Gdy dziecko się urodzi", "Gdy urząd odrzucił wniosek",
            "Zanim złożysz wniosek", "Zanim zaczniesz", "Jeśli pracodawca nie zapłaci", "_Jeśli_ masz dziecko"}
    )
    void rejectsPolishSubordinateClauses(String heading, @TempDir Path root) {
        List<Finding> findings = RULE.findings(parsed(root, LEVEL + heading, Language.POLISH));
        assertEquals(1, findings.size(), heading);
        assertTrue(findings.getFirst().message().contains("zaczynającym się od"), findings.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Zanim złożenie wniosku", "Gdy dziecko", "Po trzęsieniu ziemi", "Jeśli tak", "Gdynia i okolice",
            "Kiedy składasz dokumenty", "Przed złożeniem wniosku"}
    )
    void preservesPolishTopicsAfterASubordinatingWord(String heading, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, LEVEL + heading, Language.POLISH)), heading);
    }

    @Test
    void reportsTheSubordinatingWordAtItsSourceColumn(@TempDir Path root) {
        List<Finding> findings = RULE.findings(parsed(root, "== If you win your case", Language.ENGLISH));
        assertEquals(4, findings.getFirst().span().startColumn());
        assertEquals(5, findings.getFirst().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Odbiór jest cotygodniowy", "Raporty są gotowe"})
    void rejectsEstablishedPolishCopularClauses(String heading, @TempDir Path root) {
        assertEquals(1, RULE.findings(parsed(root, LEVEL + heading, Language.POLISH)).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Waste Collection", "Weekly Waste Collection", "Required Report Changes",
            "Collection of Is Values", "Materials That Are Required", "New York", "James Is Ready",
            "IS Values", "Collection of IS Values", "Quorin Is Ready", "Collection Is", "Is Collection Weekly",
            "No Claims That a Task Is Easy"}
    )
    void preservesNounsModifiersNamesAndUnestablishedSubjects(String heading, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, LEVEL + heading, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Warszawa jest gotowa", "Polska jest gotowa", "Odbiór cotygodniowy", "Wymagane raporty",
            "Materiały, które są wymagane"}
    )
    void preservesPolishNamesModifiersAndRelativeNounPhrases(String heading, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, LEVEL + heading, Language.POLISH)));
    }

    @Test
    void preservesAnExactDeclaredNameWithoutProtectingOtherClauses(@TempDir Path root) {
        DeclarativeHeading named = new DeclarativeHeading(new Vocabulary(Set.of("Love Is All")));
        ParsedDocument document = parsed(root, "== Love Is All\n\n== Collection Is Weekly", Language.ENGLISH);
        assertEquals(1, named.findings(document).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "****", "____", "----", "....", "--"})
    void excludesHeadingSyntaxInsideDisplayedBlocks(String delimiter, @TempDir Path root) {
        String body = "== Collection\n\n" + delimiter + "\n== Collection Is Weekly\n== Why?\n" + delimiter;
        assertEquals(List.of(), RULE.findings(parsed(root, body, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"*Collection*", "_Collection_", "`Collection`", "&#67;ollection",
            "link:https://example.test[Collection]"}
    )
    void comparesActualRenderedHeadingWords(String duplicate, @TempDir Path root) {
        ParsedDocument document = parsed(root, "== Collection\n\n== " + duplicate, Language.ENGLISH);
        List<Finding> findings = new DuplicateHeading().findings(document);
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().endsWith("Collection"));
    }

    @Test
    void preservesLiteralIdentifierCharactersAndDifferentLevels(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, "== C*\n\n== C\n\n=== C\n\n== `parse_id`\n\n== `parseid`\n\n== `ParseId`", Language.ENGLISH
        );
        assertEquals(List.of(), new DuplicateHeading().findings(document));
    }

    @Test
    void rejectsOrdinarySameLevelWordingDifferingOnlyInCase(@TempDir Path root) {
        ParsedDocument document = parsed(root, "== Results\n\n== RESULTS", Language.ENGLISH);
        assertEquals(1, new DuplicateHeading().findings(document).size());
    }

    @Test
    void treatsPresentationOnDifferentWordsAsTheSameWording(@TempDir Path root) {
        ParsedDocument document = parsed(root, "== `Alpha` Beta\n\n== Alpha `Beta`", Language.ENGLISH);
        assertEquals(1, new DuplicateHeading().findings(document).size());
    }

    @Test
    void preservesTwoDistinctCaseSensitiveCodeIdentifiers(@TempDir Path root) {
        ParsedDocument document = parsed(root, "== `parseId`\n\n== `ParseId`", Language.ENGLISH);
        assertEquals(List.of(), new DuplicateHeading().findings(document));
    }

    @Test
    void preservesTheTerminalPeriodOfAnExactDeclaredName(@TempDir Path root) {
        HeadingPunctuation punctuation = new HeadingPunctuation(new Vocabulary(Set.of("Example Inc.")));
        ParsedDocument document = parsed(root, "== Records of Example Inc.\n\n== Ordinary Records.", Language.ENGLISH);
        assertEquals(1, punctuation.findings(document).size());
        assertEquals("== Ordinary Records.".length(), punctuation.findings(document).getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"*Collection* Is Weekly", "_Collection_ Is Weekly", "Collection *Is* Weekly"})
    void retainsTheOriginalCopulaColumnThroughEmphasis(String heading, @TempDir Path root) {
        Finding finding = RULE.findings(parsed(root, LEVEL + heading, Language.ENGLISH)).getFirst();
        assertEquals("== ".length() + heading.indexOf("Is") + 1, finding.span().startColumn());
    }

    @Test
    void reportsQuestionPunctuationAtItsSourceColumn(@TempDir Path root) {
        Finding finding = RULE.findings(parsed(root, "== Collection?", Language.ENGLISH)).getFirst();
        assertEquals("== Collection?".length(), finding.span().startColumn());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Sample Document\n\n" + body);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.verified(input).orElseThrow(), language).parsed();
    }
}
