package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The characters read out of a model file written in the wire format, past the fields around them.
 *
 * <p>A model file opens with numbered fields of every wire kind before the entry that lists the
 * characters, and the entry itself is one key beside one value. A character written in four bytes
 * has to come out as itself, which is the whole reason the bytes are read rather than asked of the
 * runtime.
 */
class ModelDictionaryTest {

    private static final int VERSION_FIELD = 1;

    private static final int GRAPH_FIELD = 7;

    private static final int METADATA_FIELD = 14;

    private static final int KEY_FIELD = 1;

    private static final int VALUE_FIELD = 2;

    private static final int FIELD_SHIFT = 3;

    private static final int VARINT = 0;

    private static final int FIXED_64 = 1;

    private static final int LENGTH_DELIMITED = 2;

    private static final int FIXED_32 = 5;

    private static final int FIXED_64_BYTES = 8;

    private static final int FIXED_32_BYTES = 4;

    private static final int VERSION = 300;

    private static final int PAYLOAD_BITS = 7;

    private static final int PAYLOAD_MASK = 0x7F;

    private static final int CONTINUATION = 0x80;

    private static final String KEY = "character";

    private static final String OTHER_KEY = "producer";

    private static final String OTHER_VALUE = "someone";

    private static final String LISTED = "a\nb\n😀";

    private static final byte[] GRAPH = {1, 2, 3, 4, 5, 6, 7, 8, 9};

    @Test
    void readsTheCharactersPastTheFieldsAroundThem() {
        ByteArrayOutputStream model = new ByteArrayOutputStream();
        varint(model, VERSION_FIELD << FIELD_SHIFT | VARINT);
        varint(model, VERSION);
        varint(model, GRAPH_FIELD << FIELD_SHIFT | FIXED_64);
        model.writeBytes(new byte[FIXED_64_BYTES]);
        varint(model, GRAPH_FIELD << FIELD_SHIFT | FIXED_32);
        model.writeBytes(new byte[FIXED_32_BYTES]);
        delimited(model, GRAPH_FIELD, GRAPH);
        delimited(model, METADATA_FIELD, entry(OTHER_KEY, OTHER_VALUE));
        delimited(model, METADATA_FIELD, entry(KEY, LISTED));
        Optional<List<String>> characters = new ModelDictionary(ByteBuffer.wrap(model.toByteArray())).characters();
        assertEquals(Optional.of(List.of("a", "b", "😀")), characters);
    }

    @Test
    void readsNoCharactersOutOfAModelThatListsNone() {
        ByteArrayOutputStream model = new ByteArrayOutputStream();
        delimited(model, GRAPH_FIELD, GRAPH);
        delimited(model, METADATA_FIELD, entry(OTHER_KEY, OTHER_VALUE));
        assertTrue(new ModelDictionary(ByteBuffer.wrap(model.toByteArray())).characters().isEmpty());
    }

    private static byte[] entry(String key, String value) {
        ByteArrayOutputStream entry = new ByteArrayOutputStream();
        delimited(entry, KEY_FIELD, key.getBytes(StandardCharsets.UTF_8));
        delimited(entry, VALUE_FIELD, value.getBytes(StandardCharsets.UTF_8));
        return entry.toByteArray();
    }

    private static void delimited(ByteArrayOutputStream message, int field, byte[] payload) {
        varint(message, field << FIELD_SHIFT | LENGTH_DELIMITED);
        varint(message, payload.length);
        message.writeBytes(payload);
    }

    private static void varint(ByteArrayOutputStream message, int value) {
        int rest = value;
        while ((rest & ~PAYLOAD_MASK) != 0) {
            message.write((rest & PAYLOAD_MASK) | CONTINUATION);
            rest >>>= PAYLOAD_BITS;
        }
        message.write(rest);
    }
}
