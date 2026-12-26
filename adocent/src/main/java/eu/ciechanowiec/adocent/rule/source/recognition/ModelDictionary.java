package eu.ciechanowiec.adocent.rule.source.recognition;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * The characters a reader model lists in its own file.
 *
 * <p>A model file is a message of numbered fields in the wire format its makers publish, and the
 * characters the reader answers with lie in one of them, as one entry of a key and a value beside
 * the graph. The entry is read out of the bytes rather than asked of the runtime, because the
 * runtime hands the value back through a conversion that garbles the characters written in four
 * bytes, and the last hundreds of the list are written so.
 *
 * @param bytes the model file
 */
record ModelDictionary(ByteBuffer bytes) {

    private static final String KEY = "character";

    private static final String LINE_BREAK = "\n";

    private static final int METADATA_FIELD = 14;

    private static final int KEY_FIELD = 1;

    private static final int VALUE_FIELD = 2;

    private static final int FIELD_SHIFT = 3;

    private static final int WIRE_MASK = 0b111;

    private static final int VARINT = 0;

    private static final int FIXED_64 = 1;

    private static final int LENGTH_DELIMITED = 2;

    private static final int FIXED_32 = 5;

    private static final int FIXED_64_BYTES = 8;

    private static final int FIXED_32_BYTES = 4;

    private static final int PAYLOAD_BITS = 7;

    private static final int PAYLOAD_MASK = 0x7F;

    private static final int CONTINUATION = 0x80;

    /**
     * Reads the characters.
     *
     * @return the characters in the order the model numbers them, or nothing when the file lists
     *         none
     */
    Optional<List<String>> characters() {
        ByteBuffer message = this.bytes().duplicate();
        while (message.hasRemaining()) {
            long tag = varint(message);
            int field = Math.toIntExact(tag >>> FIELD_SHIFT);
            Optional<String> value = payload(message, Math.toIntExact(tag & WIRE_MASK))
                .filter(_ -> field == METADATA_FIELD)
                .flatMap(ModelDictionary::listed);
            if (value.isPresent()) {
                return value.map(listed -> List.of(listed.split(LINE_BREAK)));
            }
        }
        return Optional.empty();
    }

    /*
     * Steps over one field and hands back its bytes when it is one of the length-delimited fields,
     * which is the kind the entry is.
     */
    private static Optional<ByteBuffer> payload(ByteBuffer message, int wire) {
        return switch (wire) {
            case VARINT -> pastVarint(message);
            case FIXED_64 -> past(message, FIXED_64_BYTES);
            case FIXED_32 -> past(message, FIXED_32_BYTES);
            case LENGTH_DELIMITED -> Optional.of(sliced(message, Math.toIntExact(varint(message))));
            default -> throw new IllegalStateException("Unknown wire type " + wire);
        };
    }

    private static Optional<ByteBuffer> pastVarint(ByteBuffer message) {
        varint(message);
        return Optional.empty();
    }

    private static Optional<ByteBuffer> past(ByteBuffer message, int bytes) {
        message.position(message.position() + bytes);
        return Optional.empty();
    }

    private static Optional<String> listed(ByteBuffer entry) {
        Entry read = new Entry("", "");
        while (entry.hasRemaining()) {
            long tag = varint(entry);
            read = read.with(
                Math.toIntExact(tag >>> FIELD_SHIFT),
                payload(entry, Math.toIntExact(tag & WIRE_MASK)).map(
                    payload -> StandardCharsets.UTF_8.decode(payload).toString()
                )
            );
        }
        return KEY.equals(read.key()) ? Optional.of(read.value()) : Optional.empty();
    }

    private static ByteBuffer sliced(ByteBuffer message, int length) {
        ByteBuffer slice = message.slice(message.position(), length);
        message.position(message.position() + length);
        return slice;
    }

    private static long varint(ByteBuffer message) {
        long value = 0;
        int shift = 0;
        int read = CONTINUATION;
        while ((read & CONTINUATION) != 0) {
            read = message.get() & (PAYLOAD_MASK | CONTINUATION);
            value |= (long) (read & PAYLOAD_MASK) << shift;
            shift += PAYLOAD_BITS;
        }
        return value;
    }

    private record Entry(String key, String value) {

        Entry with(int field, Optional<String> text) {
            String read = text.orElse("");
            return new Entry(
                field == KEY_FIELD ? read : this.key(),
                field == VALUE_FIELD ? read : this.value()
            );
        }
    }
}
