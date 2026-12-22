package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.extraction.ArchiveState;
import eu.ciechanowiec.adocent.rule.source.extraction.ReadText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognizedText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A quote of a scan is found along the rows of a table or down its columns, whichever apostrophe either
 * side writes, and is never pieced together out of both readings.
 */
class RecognizedQuoteTest {

    private static final int APOSTROPHE = 0x2019;

    private static final RecognizedText SCAN = new RecognizedText(
        "The cook doesn't mind it.\nthe copper Stir the soup,\nkettle salt, and pepper.\nServed.",
        Optional.of(
            "The cook doesn't mind it.\nthe copper\nkettle\nStir the soup,\nsalt, and pepper.\nServed."
        )
    );

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Stir the soup, salt, and pepper|VERIFIED", "the copper kettle|VERIFIED",
            "the copper Stir the soup|VERIFIED", "The cook doesn't mind it|VERIFIED",
            "Stir the soup [...] Served|VERIFIED",
            "Stir the salt, and pepper|UNRECOGNIZED", "The cook does mind it|UNRECOGNIZED",
            "the copper Stir the soup, salt|UNRECOGNIZED", "The cook doesnt mind it|UNRECOGNIZED",
            "the copper Stir [...] soup, salt|UNRECOGNIZED", "Served [...] Stir the soup|UNRECOGNIZED"
        }
    )
    void looksForAQuoteInOneReadingAtATime(String quote, QuoteOutcome expected, @TempDir Path root) {
        assertEquals(expected, outcome(quote, root), quote);
    }

    @Test
    void readsATypographicApostropheAsTheTypewriterOneOfTheScan(@TempDir Path root) {
        String quote = "The cook doesn" + Character.toString(APOSTROPHE) + "t mind it";
        assertEquals(QuoteOutcome.VERIFIED, outcome(quote, root));
    }

    @SneakyThrows
    private static QuoteOutcome outcome(CharSequence quote, Path root) {
        Path scan = root.resolve("scan.png");
        Files.writeString(scan, "the bytes of a picture");
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        cache.remember(ArchiveState.of(scan), ReadText.recognized(Optional.of(SCAN)));
        return SearchedSource.of(scan, cache).outcome(quote);
    }
}
