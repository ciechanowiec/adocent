package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReplacementProtectionTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final int AUTHORED_LINE = 10;

    @ParameterizedTest
    @ValueSource(strings = {"bussiness", "aeroplane", "add-ob", "aerogrammes"})
    void preservesQuoteBlocksAndEvidencedInlineOriginalsWhileCheckingAuthorWording(
        String term, @TempDir Path workspace
    ) {
        String prose = """
            [quote]
            ____
            The %s is ready.
            ____

            The notice says "The %s is ready."

            The %s is ready.
            """.formatted(term, term, term);
        List<LanguageToolFinding> raised = replacements(workspace, prose, NOTHING);
        assertEquals(1, raised.size());
        assertEquals(AUTHORED_LINE, raised.getFirst().finding().span().startLine());
    }

    @ParameterizedTest
    @ValueSource(strings = {"bussiness", "aeroplane", "add-ob", "aerogrammes"})
    void preservesTechnicalLiteralsWithoutAcceptingTheSameOrdinaryWord(String term, @TempDir Path workspace) {
        assertEquals(List.of(), replacements(workspace, "The `" + term + "` key is set.", NOTHING));
        assertEquals(1, replacements(workspace, "The " + term + " is ready.", NOTHING).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"bussiness", "aeroplane", "add-ob", "aerogrammes"})
    void preservesOnlyTheCompleteExactVocabularyName(String term, @TempDir Path workspace) {
        Vocabulary named = new Vocabulary(Set.of(term + " Kit"));
        assertEquals(List.of(), replacements(workspace, "The " + term + " Kit is ready.", named));
        assertEquals(List.of(), replacements(workspace, "The _" + term + " Kit_ is ready.", named));
        assertEquals(List.of(), replacements(workspace, "The __" + term + " Kit__ is ready.", named));
        assertEquals(1, replacements(workspace, "The " + term + " kit is ready.", named).size());
        assertEquals(1, replacements(workspace, "The " + term + " is ready.", named).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"bussiness", "aeroplane"})
    void retainsExplicitSingleWordSpellingAcceptance(String term, @TempDir Path workspace) {
        assertEquals(List.of(), replacements(workspace, "The " + term + " is ready.", new Vocabulary(Set.of(term))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bussiness", "aeroplane", "add-ob", "aerogrammes"})
    void protectsDeclaredExactTitlesWithoutHidingPartialOrUnmarkedMentions(String term, @TempDir Path workspace) {
        String fields = "\n\n[[sources]]\n== Sources\n\n. [[record,Record]]_Record_\n"
            + "[horizontal.source-fields]\nTitle:: The " + term + " Manual\nBy:: email\n";
        String title = "The " + term + " Manual";
        assertEquals(List.of(), replacements(workspace, "The note cites _" + title + "_." + fields, NOTHING));
        assertEquals(1, replacements(workspace, "The note cites " + title + "." + fields, NOTHING).size());
        assertEquals(1, replacements(workspace, "The note cites _" + term + "_." + fields, NOTHING).size());
    }

    @SneakyThrows
    private static List<LanguageToolFinding> replacements(Path workspace, String prose, Vocabulary vocabulary) {
        Path input = workspace.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose);
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        return new LanguageToolCheck(document, vocabulary).raised().stream()
            .filter(finding -> Set.of("EN_SIMPLE_REPLACE", "EN_US_SIMPLE_REPLACE").contains(finding.rule().name()))
            .toList();
    }
}
