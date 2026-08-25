package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Sentence;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SentencesTest {

    private static final AttributeText NONE = new AttributeText(Map.of());

    /* The last column of the line the English prose is written on. */
    private static final int WORDS_END = 17;

    /* The last column of the line the Polish prose is written on. */
    private static final int POLISH_END = 31;

    @Test
    void findsNoSentenceInAStretchOfWhitespaceAlone(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources("   \nWord written.   \n");
        assertEquals(List.of(), sentencesOf(new SourceFragment(source, 1, 1, 1, 3)));
    }

    @Test
    void leavesTheWhitespaceAfterASentenceOutOfIt(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources("   \nWord written.   \n");
        List<Sentence> found = sentencesOf(new SourceFragment(source, 2, 1, 1, WORDS_END));
        assertEquals(List.of("Word written."), found.stream().map(Sentence::text).toList());
        assertEquals(Fixtures.span("plain.adoc 2:1-2:13"), found.getFirst().span());
    }

    @Test
    void splitsPolishProseByThePolishSentenceBoundaries(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources("Pierwsze zdanie. Drugie zdanie.\n");
        List<Sentence> found = new Sentences(
            new SourceFragment(source, 1, 1, 1, POLISH_END), Language.POLISH, NONE
        ).all();
        assertEquals(List.of("Pierwsze zdanie.", "Drugie zdanie."), found.stream().map(Sentence::text).toList());
        assertEquals(List.of("Drugie", "zdanie"), found.get(1).words());
    }

    private static List<Sentence> sentencesOf(SourceFragment fragment) {
        return new Sentences(fragment, Language.ENGLISH, NONE).all();
    }
}
