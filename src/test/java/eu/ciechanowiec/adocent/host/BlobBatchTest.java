package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The binary batch grammar yields each blob in the order asked and refuses any other answer.
 */
class BlobBatchTest {

    @Test
    void readsTheBytesOfEachBlobInTheOrderTheyWereAskedFor() {
        byte[] binary = {0, '\n', -1, '\r'};
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.writeBytes("first blob 4\n".getBytes(StandardCharsets.US_ASCII));
        output.writeBytes(binary);
        output.writeBytes("\nsecond blob 0\n\n".getBytes(StandardCharsets.US_ASCII));
        List<byte[]> contents = new BlobBatch(output.toByteArray()).contents(List.of("first", "second"));
        assertEquals(2, contents.size());
        assertArrayEquals(binary, contents.getFirst());
        assertArrayEquals(new byte[0], contents.get(1));
    }

    @Test
    void readsNoBlobFromAnEmptyAnswerToNoQuestion() {
        assertEquals(List.of(), new BlobBatch(new byte[0]).contents(List.of()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "other blob 0\n\n", "object tree 0\n\n", "object blob 2\nx\n", "object blob 1\nx!",
            "object blob 0\n\nextra", "object blob -1\n", "object blob invalid\n", "object missing", ""
        }
    )
    void refusesIncompleteOrUnexpectedBlobRecords(String output) {
        BlobBatch batch = new BlobBatch(output.getBytes(StandardCharsets.US_ASCII));
        assertThrows(FailedRunException.class, () -> batch.contents(List.of("object")));
    }
}
