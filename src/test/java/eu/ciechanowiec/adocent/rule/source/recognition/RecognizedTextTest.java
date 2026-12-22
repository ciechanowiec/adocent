package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Both readings of a text survive being kept in a file, and a document has columns when a page has them.
 */
class RecognizedTextTest {

    private static final RecognizedText PLAIN = new RecognizedText("plain", Optional.empty());

    private static final RecognizedText TABLE = new RecognizedText("a b\nc d", Optional.of("a\nc\nb\nd"));

    @ParameterizedTest
    @CsvSource({"rows,columns", "rows,", "'',"})
    void givesBackWhatWasKept(String rows, @Nullable String columns) {
        RecognizedText text = new RecognizedText(rows, Optional.ofNullable(columns));
        assertEquals(text, RecognizedText.kept(text.written()));
    }

    @Test
    void joinsPagesInBothReadings() {
        assertEquals(
            new RecognizedText("plain\na b\nc d\nplain", Optional.of("plain\na\nc\nb\nd\nplain")),
            RecognizedText.paged(List.of(PLAIN, TABLE, PLAIN))
        );
    }

    @Test
    void joinsPagesWithoutATableInOneReading() {
        assertEquals(new RecognizedText("plain\nplain", Optional.empty()), RecognizedText.paged(List.of(PLAIN, PLAIN)));
    }
}
