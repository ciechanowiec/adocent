package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Definite finite clauses stand as prose even without normal sentence marks, while genuine nominal
 * fragments remain nonstanding. A finding over some of a sentence's words is
 * placed at their columns when the sentence is written on one line and over the whole sentence
 * otherwise.
 */
class TaggedSentenceTest {

    private static final String NAME = "document.adoc";

    private static final String MESSAGE = "said";

    private static final int VERB = 2;

    private static final int OF = 5;

    private static final int PHRASE_START = 15;

    private static final int PHRASE_END = 40;

    @Test
    void readsAListItemFragmentAsNotStanding(@TempDir Path root) {
        assertFalse(sentences(root, "* this pool").getFirst().standing());
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "."})
    void readsADefiniteClauseAsStandingDespiteMissingSentenceMarks(String marker, @TempDir Path root) {
        assertTrue(sentences(root, marker + " this is the pool").getFirst().standing());
    }

    @Test
    void readsANumberedParagraphAsStanding(@TempDir Path root) {
        assertTrue(sentences(root, ". This is the pool.").getFirst().standing());
    }

    @Test
    void readsAParagraphSentenceAsStanding(@TempDir Path root) {
        assertTrue(sentences(root, "This is the pool.").getFirst().standing());
    }

    @Test
    void readsNothingBeyondTheLastToken(@TempDir Path root) {
        TaggedSentence sentence = sentences(root, "This is the pool.").getFirst();
        assertTrue(sentence.at(sentence.tokens().size()).isEmpty());
    }

    @Test
    void placesAPhraseAtItsColumnsOnOneLine(@TempDir Path root) {
        TaggedSentence sentence = sentences(root, "The framework performs the resolution of dependencies.").getFirst();
        Finding found = sentence.found(sentence.tokens().get(VERB), sentence.tokens().get(OF), MESSAGE);
        assertEquals(PHRASE_START, found.span().startColumn());
        assertEquals(PHRASE_END, found.span().endColumn());
    }

    @Test
    void placesAPhraseOfAWrappedSentenceOverTheWholeSentence(@TempDir Path root) {
        TaggedSentence sentence = sentences(root, "The framework performs the%nresolution of dependencies.".formatted())
            .getFirst();
        Finding found = sentence.found(sentence.tokens().get(VERB), sentence.tokens().get(OF), MESSAGE);
        SourceSpan whole = sentence.sentence().span();
        assertEquals(whole, found.span());
    }

    @Test
    void quotesAPhraseWithItsLineBreakFolded(@TempDir Path root) {
        TaggedSentence sentence = sentences(root, "The framework performs the%nresolution of dependencies.".formatted())
            .getFirst();
        assertEquals(
            "performs the resolution of", sentence.quoted(sentence.tokens().get(VERB), sentence.tokens().get(OF))
        );
    }

    @SneakyThrows
    private static List<TaggedSentence> sentences(Path root, String prose) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
        return TaggedSentence.of(document);
    }
}
