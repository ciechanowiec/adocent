package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.prose.ParagraphShape;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native titles retain wording checks without acquiring the obligations of body sentences.
 */
class BlockTitleGrammarTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String LITERAL = "\n....\nplain output\n....\n";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Anatomy of a single node - its identity, properties, and child nodes",
            "The report contains the names of all the people in the village",
            "the report contains the names of all the people in the village.",
            "*Names* of the people in the village"
        }
    )
    void leavesSentenceShapeUnassessedInTitles(String title, @TempDir Path root) {
        ParsedDocument parsed = parsed(root, "." + title + LITERAL, Language.ENGLISH);
        assertFalse(new ParagraphShape(parsed.document().body().paragraphs().getFirst()).standing());
        List<String> shape = new LanguageToolCheck(parsed, NOTHING).raised().stream()
            .map(finding -> finding.rule().name()).filter(
                name -> name.startsWith("PUNCTUATION_PARAGRAPH_END") || "UPPERCASE_SENTENCE_START".equals(name)
            ).toList();
        assertEquals(List.of(), shape);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "....\noutput\n....", "[source,text]\n----\noutput\n----",
            "[cols=\"1,1\"]\n|===\n|Name |Value\n|===", "image::gate.svg[Gate]",
            "====\nThe guard reads the report.\n===="
        }
    )
    void retainsTheRoleOfEachNativeBlockTitle(String block, @TempDir Path root) {
        List<Paragraph> titles = parsed(root, ".*Names* of the people\n" + block, Language.ENGLISH)
            .document().body().paragraphs().stream()
            .filter(paragraph -> "*Names* of the people".equals(paragraph.text())).toList();
        assertEquals(1, titles.size());
        assertTrue(titles.getFirst().blockTitle());
        assertFalse(new ParagraphShape(titles.getFirst()).standing());
    }

    @Test
    @SneakyThrows
    void preservesSourceOwnershipWhenATitleContainsAnAttribute(@TempDir Path root) {
        Files.writeString(root.resolve("attributes.adoc"), ":people: the people\n");
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Title\ninclude::attributes.adoc[]\n\n.Names of {people}\n....\noutput\n....\n");
        ProjectRepository repository = new ProjectRepository(root);
        Paragraph title = new DocumentParse(repository, repository.required(input), Language.ENGLISH)
            .parsed().document().body().paragraphs().getFirst();
        assertEquals("Names of the people", title.text());
        assertTrue(title.blockTitle());
        assertEquals(4, title.span().startLine());
    }

    @Test
    void doesNotInheritTitleIdentityIntoEnclosedProse(@TempDir Path root) {
        String body = """
            .Scope title
            --
            The guard watches the gate.
            --

            The clerk checks the gate.
            """;
        List<Paragraph> paragraphs = parsed(root, body, Language.ENGLISH).document().body().paragraphs();
        assertEquals(List.of(true, false, false), paragraphs.stream().map(Paragraph::blockTitle).toList());
    }

    @Test
    void refusesAuthoredTitleEvidence(@TempDir Path root) {
        String body = "[adocent-title-source=\"Invented title\"]\nThe guard watches the gate.\n";
        List<Paragraph> paragraphs = parsed(root, body, Language.ENGLISH).document().body().paragraphs();
        assertEquals(1, paragraphs.size());
        assertFalse(paragraphs.getFirst().blockTitle());
        assertTrue(new ParagraphShape(paragraphs.getFirst()).standing());
    }

    @ParameterizedTest
    @CsvSource({"ENGLISH, Names of the people", "POLISH, Nazwy wszystkich osób"})
    void preservesNativeTitleOwnershipInBothLanguages(Language language, String title, @TempDir Path root) {
        ParsedDocument parsed = parsed(root, "." + title + LITERAL, language);
        assertFalse(new ParagraphShape(parsed.document().body().paragraphs().getFirst()).standing());
        assertEquals(List.of(), new LanguageToolCheck(parsed, NOTHING).raised());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsSpellingAndOriginalTitleCoordinates(Language language, @TempDir Path root) {
        String title = language == Language.ENGLISH ? "The zzzxqq report" : "Raport zzzxqq";
        List<LanguageToolFinding> spelling = new LanguageToolCheck(
            parsed(root, "." + title + LITERAL, language), NOTHING
        ).raised().stream().filter(finding -> finding.rule().name().startsWith("MORFOLOGIK_RULE_")).toList();
        assertEquals(1, spelling.size());
        assertEquals(3, spelling.getFirst().finding().span().startLine());
        assertEquals(title.indexOf("zzzxqq") + 2, spelling.getFirst().finding().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ". The clerk keeps a record.\n+\n"})
    void keepsOrdinaryParagraphEndingsChecked(String before, @TempDir Path root) {
        List<LanguageToolFinding> findings = new LanguageToolCheck(
            parsed(root, before + "The report contains the names of all the people in the village\n", Language.ENGLISH),
            NOTHING
        ).raised();
        assertTrue(
            findings.stream().anyMatch(finding -> finding.rule().name().startsWith("PUNCTUATION_PARAGRAPH_END"))
        );
    }

    @Test
    @SneakyThrows
    void retainsTitleOwnershipInRepeatedIncludesAndCells(@TempDir Path root) {
        Files.writeString(root.resolve("title.adoc"), ".Names of the people" + LITERAL);
        String body = """
            include::title.adoc[]

            [cols="a,a"]
            |===
            a|
            include::title.adoc[]
            a|.Another title
            ....
            other output
            ....
            |===
            """;
        List<Paragraph> paragraphs = parsed(root, body, Language.ENGLISH).document().body().paragraphs();
        List<Paragraph> titles = paragraphs.stream().filter(paragraph -> paragraph.text().contains("Names of"))
            .toList();
        assertEquals(2, titles.size());
        assertTrue(titles.stream().noneMatch(paragraph -> new ParagraphShape(paragraph).standing()));
        assertTrue(titles.stream().allMatch(paragraph -> Path.of("title.adoc").equals(paragraph.span().path())));
        assertTrue(titles.stream().anyMatch(paragraph -> paragraph.cell().isPresent()));
    }

    @Test
    void leavesDisplayedTitleSyntaxInsideCode(@TempDir Path root) {
        String body = "[source,asciidoc]\n------\n.A zzzxqq title\n....\noutput\n....\n------\n";
        ParsedDocument parsed = parsed(root, body, Language.ENGLISH);
        assertEquals(List.of(), parsed.document().body().paragraphs());
        assertEquals(List.of(), new LanguageToolCheck(parsed, NOTHING).raised());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Title\n\n" + body);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
