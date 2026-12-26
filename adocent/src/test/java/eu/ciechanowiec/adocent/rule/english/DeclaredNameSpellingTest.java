package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
 * A British spelling standing inside an exact name the vocabulary declares is the name's own
 * spelling and is passed over. The same word written outside that name, and a part of the name
 * written on its own, are the document's own choice and stay reported.
 */
class DeclaredNameSpellingTest {

    private static final String NAME = "Riverside Rowing Centre";

    private static final Vocabulary DECLARING = new Vocabulary(Set.of(NAME));

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String OBJECTION
        = "'%s' is British spelling; American English writes '%s'";

    @Test
    void excludesExactNamesBeforeChoosingOrdinarySpelling(@TempDir Path workspace) {
        String body = "The " + NAME + " opens. The center opens. A centre opens.";
        ParsedDocument document = parsed(workspace, body);
        List<Finding> findings = new ConsistentSpelling(DECLARING).findings(document);
        assertEquals(1, findings.size());
        assertEquals(body.lastIndexOf("centre") + 1, findings.getFirst().span().startColumn());
    }

    @Test
    void quoteBlocksCannotChooseOrdinarySpelling(@TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "[quote]\n____\nThe colour is blue.\n____\n\nThe color is blue.");
        assertEquals(List.of(), new AmericanSpelling(NOTHING).findings(document));
        assertEquals(List.of(), new ConsistentSpelling(NOTHING).findings(document));
    }

    @ParameterizedTest
    @ValueSource(strings = {"The colour follows the color.", "The color follows the colour."})
    void choosesAmericanSpellingInEitherOrder(String body, @TempDir Path workspace) {
        List<Finding> findings = new ConsistentSpelling(NOTHING).findings(parsed(workspace, body));
        assertEquals(1, findings.size());
        assertEquals(body.indexOf("colour") + 1, findings.getFirst().span().startColumn());
        assertEquals("'colour' conflicts with the document's spelling 'color'", findings.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(strings = {"The adviser follows the advisor.", "The advisor follows the adviser."})
    void retainsFirstChoiceBetweenAcceptedAmericanVariants(String body, @TempDir Path workspace) {
        List<Finding> findings = new ConsistentSpelling(NOTHING).findings(parsed(workspace, body));
        assertEquals(1, findings.size());
        assertEquals(body.lastIndexOf("advis") + 1, findings.getFirst().span().startColumn());
    }

    @Test
    void passesOverTheBritishSpellingInsideADeclaredName(@TempDir Path workspace) {
        assertEquals(
            List.of(), raised(workspace, "The %s opens in March.".formatted(NAME), DECLARING)
        );
    }

    @Test
    void reportsThatSameSentenceWhereNoNameIsDeclared(@TempDir Path workspace) {
        assertEquals(
            List.of(OBJECTION.formatted("Centre", "Center")),
            raised(workspace, "The %s opens in March.".formatted(NAME), NOTHING)
        );
    }

    @Test
    void reportsTheWordWrittenOutsideTheDeclaredName(@TempDir Path workspace) {
        assertEquals(
            List.of(OBJECTION.formatted("centre", "center")),
            raised(workspace, "The %s is a centre of rowing.".formatted(NAME), DECLARING)
        );
    }

    @Test
    void reportsAPartOfTheNameWrittenOnItsOwn(@TempDir Path workspace) {
        assertEquals(
            List.of(OBJECTION.formatted("Centre", "Center")),
            raised(workspace, "The Rowing Centre opens in March.", DECLARING)
        );
    }

    @SneakyThrows
    private static List<String> raised(Path workspace, String sentence, Vocabulary vocabulary) {
        ParsedDocument document = parsed(workspace, sentence);
        return new AmericanSpelling(vocabulary).findings(document)
            .stream()
            .map(Finding::message)
            .toList();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String sentence) {
        Path written = workspace.resolve("notes.adoc");
        Files.writeString(written, "= Notes%n%n%s%n".formatted(sentence));
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(written), Language.ENGLISH).parsed();
    }
}
