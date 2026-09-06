package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
        = "'%s' is British spelling, where the document spells the word the American way";

    @Test
    void passesOverTheBritishSpellingInsideADeclaredName(@TempDir Path workspace) {
        assertEquals(
            List.of(), raised(workspace, "The %s opens in March.".formatted(NAME), DECLARING)
        );
    }

    @Test
    void reportsThatSameSentenceWhereNoNameIsDeclared(@TempDir Path workspace) {
        assertEquals(
            List.of(OBJECTION.formatted("Centre")),
            raised(workspace, "The %s opens in March.".formatted(NAME), NOTHING)
        );
    }

    @Test
    void reportsTheWordWrittenOutsideTheDeclaredName(@TempDir Path workspace) {
        assertEquals(
            List.of(OBJECTION.formatted("centre")),
            raised(workspace, "The %s is a centre of rowing.".formatted(NAME), DECLARING)
        );
    }

    @Test
    void reportsAPartOfTheNameWrittenOnItsOwn(@TempDir Path workspace) {
        assertEquals(
            List.of(OBJECTION.formatted("Centre")),
            raised(workspace, "The Rowing Centre opens in March.", DECLARING)
        );
    }

    @SneakyThrows
    private static List<String> raised(Path workspace, String sentence, Vocabulary vocabulary) {
        Path written = workspace.resolve("notes.adoc");
        Files.writeString(written, "= Notes%n%n%s%n".formatted(sentence));
        ProjectRepository repository = new ProjectRepository(workspace);
        Document document
            = new DocumentParse(repository, repository.required(written), Language.ENGLISH).model();
        return new AmericanSpelling(vocabulary).findings(document)
            .stream()
            .map(Finding::message)
            .toList();
    }
}
