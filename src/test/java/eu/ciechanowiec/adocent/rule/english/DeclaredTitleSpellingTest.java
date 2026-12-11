package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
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

class DeclaredTitleSpellingTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String TITLE = "The Colour Manual";

    private static final String FIELDS = "[horizontal.source-fields]\nTitle:: " + TITLE + "\nBy:: email\n";

    @ParameterizedTest
    @ValueSource(strings = {"_The Colour Manual_", "__The Colour Manual__"})
    void protectsExactItalicizedTitlesAcrossBothSpellingPaths(String mention, @TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "The report cites " + mention + ". The color is blue.", FIELDS);
        assertEquals(List.of(), new AmericanSpelling(NOTHING).findings(document));
        assertEquals(List.of(), new ConsistentSpelling(NOTHING).findings(document));
        assertTrue(
            new LanguageToolCheck(document, NOTHING).raised().stream()
                .noneMatch(finding -> "MORFOLOGIK_RULE_EN_US".equals(finding.rule().name()))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"The Colour Manual", "_Some Colour Manual_", "_The colour Manual_", "_The Colour Manual Revised_"}
    )
    void preservesChecksOutsideTheCompleteMarkedTitle(String mention, @TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "The report cites " + mention + ". The color is blue.", FIELDS);
        assertEquals(1, new AmericanSpelling(NOTHING).findings(document).size());
        assertEquals(1, new ConsistentSpelling(NOTHING).findings(document).size());
        assertTrue(
            new LanguageToolCheck(document, NOTHING).raised().stream()
                .anyMatch(finding -> "MORFOLOGIK_RULE_EN_US".equals(finding.rule().name()))
        );
    }

    @Test
    void retainsOrdinaryWordsBesideTheProtectedTitle(@TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "The colour of _The Colour Manual_ matches the color.", FIELDS);
        assertEquals(1, new AmericanSpelling(NOTHING).findings(document).size());
        assertEquals(1, new ConsistentSpelling(NOTHING).findings(document).size());
        assertEquals(5, new ConsistentSpelling(NOTHING).findings(document).getFirst().span().startColumn());
    }

    @Test
    void keepsPartialSingleWordItalicsAvailableToSpelling(@TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "The report cites _Colour_.", FIELDS);
        assertTrue(new AuthorWording(document).text().contains("_Colour_"));
        assertTrue(
            new LanguageToolCheck(document, NOTHING).raised().stream()
                .anyMatch(finding -> "MORFOLOGIK_RULE_EN_US".equals(finding.rule().name()))
        );
    }

    @Test
    void protectsAnEvidencedQuotationThatContainsAMarkedTitle(@TempDir Path workspace) {
        String original = "_The Colour Manual_ uses colour.";
        ParsedDocument document = parsed(
            workspace, "[quote]\n____\n" + original + "\n____\n\nThe notice quotes \"" + original + "\"", FIELDS
        );
        assertEquals(List.of(), new AmericanSpelling(NOTHING).findings(document));
        assertTrue(
            new LanguageToolCheck(document, NOTHING).raised().stream()
                .noneMatch(finding -> "MORFOLOGIK_RULE_EN_US".equals(finding.rule().name()))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"link:_Manual_/colour.adoc[Guide]", "xref:_Manual_/colour.adoc[Guide]"})
    void titleMatchingCannotExposeAMacroTarget(String reference, @TempDir Path workspace) {
        ParsedDocument document = parsed(
            workspace, "The note cites " + reference + ".", FIELDS.replace(TITLE, "Manual")
        );
        assertEquals(List.of(), new AmericanSpelling(NOTHING).findings(document));
        assertTrue(new AuthorWording(document).masked().at(3).text().contains("Guide"));
        assertTrue(new AuthorWording(document).masked().at(3).text().contains("The note cites"));
    }

    @Test
    void protectsATitleContainingQuotationMarks(@TempDir Path workspace) {
        String title = "The \"Colour\" Manual";
        ParsedDocument document = parsed(workspace, "The note cites _" + title + "_.", FIELDS.replace(TITLE, title));
        assertEquals(List.of(), new AmericanSpelling(NOTHING).findings(document));
        assertTrue(
            new LanguageToolCheck(document, NOTHING).raised().stream()
                .noneMatch(finding -> "MORFOLOGIK_RULE_EN_US".equals(finding.rule().name()))
        );
    }

    @Test
    void keepsTheSourceOnlyViewSeparateFromDeclaredTitleEvidence(@TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "The report cites _The Colour Manual_.", FIELDS);
        assertTrue(new AuthorWording(document.document().source()).text().contains("_The Colour Manual_"));
        assertTrue(new AuthorWording(document).masked().at(3).text().contains("The report cites"));
        assertEquals(
            "The report cites " + " ".repeat(TITLE.length() + 2) + ".",
            new AuthorWording(document).masked().at(3).text()
        );
    }

    @Test
    void usesKnownTitleValuesWithoutInventingTheirCharacterPositions(@TempDir Path workspace) {
        String fields = FIELDS.replace("Title:: " + TITLE, "ifdef::backend-html5[]\nTitle:: " + TITLE + "\nendif::[]");
        ParsedDocument document = parsed(workspace, "The report cites _The Colour Manual_. The color is blue.", fields);
        assertEquals(
            List.of(), document.facts().sourceRecords().getFirst()
                .fields().orElseThrow().values().getFirst().positions()
        );
        assertEquals(TITLE, document.document().markup().bibliography().getFirst().fields().get(CommonField.TITLE));
        assertEquals(List.of(), new AmericanSpelling(NOTHING).findings(document));
        assertEquals(List.of(), new ConsistentSpelling(NOTHING).findings(document));
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String sentence, String fields) {
        Path input = workspace.resolve("notes.adoc");
        Files.writeString(
            input, "= Notes\n\n" + sentence + "\n\n[[sources]]\n== Sources\n\n"
                + ". [[record,Record]]_Record_\n" + fields
        );
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
