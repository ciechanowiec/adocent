package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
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
 * Which sentence openers the rule objects to: a demonstrative followed by a verb, with or without
 * an adverb between them, and which it leaves alone: a demonstrative followed by its noun, a word
 * that reads as a noun as well as a verb, and a fragment on a list-item line or in a table cell. A
 * definite finite clause on an item line is a sentence even when its normal marks are missing.
 */
class BareDemonstrativeTest {

    private static final String NAME = "document.adoc";

    private static final String BARE_THIS
        = "Sentence opens with a bare 'This'; name the noun it refers to, as in this change or that release";

    private static final String BARE_THESE
        = "Sentence opens with a bare 'These'; name the noun it refers to, as in this change or that release";

    @Test
    void objectsToADemonstrativeFollowedByAVerb(@TempDir Path root) {
        assertEquals(List.of(BARE_THIS), messages(root, "This is the last chapter of the book."));
    }

    @Test
    void objectsToAPluralDemonstrativeFollowedByAVerb(@TempDir Path root) {
        assertEquals(List.of(BARE_THESE), messages(root, "These are the findings of the review."));
    }

    @Test
    void objectsToADemonstrativeWithAnAdverbBeforeTheVerb(@TempDir Path root) {
        assertEquals(List.of(BARE_THIS), messages(root, "This clearly is a defect of the parser."));
    }

    @Test
    void leavesADemonstrativeFollowedByItsNounAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "This change fixes the timeout of the pool."));
    }

    @Test
    void leavesAWordReadAsANounAsWellAsAVerbAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "This process runs every night."));
    }

    @Test
    void leavesAListItemFragmentAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "* this pool"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "."})
    void rejectsTheBareDemonstrativeInAMalformedFiniteSentence(String marker, @TempDir Path root) {
        assertEquals(List.of(BARE_THIS.replace("'This'", "'this'")), messages(root, marker + " this is the pool"));
    }

    @Test
    void objectsToABareDemonstrativeInANumberedParagraph(@TempDir Path root) {
        assertEquals(List.of(BARE_THESE), messages(root, ". These are the findings of the review."));
    }

    /*
     * The four demonstratives are written as other parts of speech too. A that opening a clause it
     * subordinates is one, and the tag rather than the spelling is what tells the two apart.
     */
    @Test
    void leavesADemonstrativeSpellingThatIsNoDeterminerAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "That the pool stays warm matters to the reader."));
    }

    @Test
    void leavesATableCellAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "|===%n|This is the pool.%n|===".formatted()));
    }

    @SneakyThrows
    private static List<String> messages(Path root, String prose) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
        return new BareDemonstrative().findings(document).stream().map(Finding::message).toList();
    }
}
