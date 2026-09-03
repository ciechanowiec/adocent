package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.model.ModelDirectory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The vocabulary numbers a sentence the way the model was trained to read it: lowered, stripped of
 * accents, split at punctuation, cut into the longest known pieces, capped, and framed by the two
 * markers.
 */
class WordPiecesTest {

    private static final String VOCABULARY = "all-MiniLM-L6-v2_vocab.txt";

    private static final List<Long> INVALIDATED = List.of(101L, 1996L, 17_053L, 2003L, 19_528L, 4383L, 1012L, 102L);

    private static final List<Long> UNKNOWN_ONLY = List.of(101L, 100L, 102L);

    private static final int LONGEST_WORD = 100;

    private static final int MOST_PIECES = 256;

    private static final int MANY_WORDS = 300;

    private static final long SEPARATOR = 102L;

    @Test
    void numbersASentenceWithItsPiecesBetweenTheMarkers() {
        assertEquals(INVALIDATED, installed().ids("The cache is invalidated."));
    }

    @Test
    void readsCaseAndAccentsAsTheSameWord() {
        assertEquals(installed().ids("the cafe"), installed().ids("The café"));
    }

    @Test
    void readsPunctuationAsItsOwnPiece() {
        assertEquals(installed().ids("cache ,"), installed().ids("cache,"));
    }

    @Test
    void readsAWordLongerThanTheModelAllowsAsUnknown() {
        assertEquals(UNKNOWN_ONLY, installed().ids("a".repeat(LONGEST_WORD + 1)));
    }

    @Test
    void capsThePiecesAndKeepsTheSeparatorLast() {
        List<Long> ids = installed().ids(String.join(" ", Collections.nCopies(MANY_WORDS, "cache")));
        assertEquals(MOST_PIECES, ids.size());
        assertEquals(SEPARATOR, ids.getLast());
    }

    @Test
    @SneakyThrows
    void stopsTheRunOverAVocabularyLackingAMarker(@TempDir Path directory) {
        Path file = Files.writeString(directory.resolve(VOCABULARY), "[CLS]%n[UNK]%ncache%n".formatted());
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> WordPieces.of(file));
        assertTrue(String.valueOf(stopped.getMessage()).contains("[SEP]"));
    }

    private static WordPieces installed() {
        return WordPieces.of(ModelDirectory.installed().directory().resolve(VOCABULARY));
    }
}
