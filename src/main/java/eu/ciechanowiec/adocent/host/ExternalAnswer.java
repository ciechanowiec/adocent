package eu.ciechanowiec.adocent.host;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * What one completed call of an external tool said, and the code it ended with.
 *
 * @param code   the exit code the call returned
 * @param output the bytes the call wrote to its standard output, without decoding binary content
 */
public record ExternalAnswer(int code, ByteBuffer output) {

    /**
     * Keeps the bytes the call wrote out of reach of whoever handed them over.
     */
    public ExternalAnswer {
        output = output.asReadOnlyBuffer();
    }

    @Override
    public ByteBuffer output() {
        return this.output.asReadOnlyBuffer();
    }

    /**
     * Gives every byte the call wrote.
     *
     * @return a copy of what the call wrote
     */
    public byte[] bytes() {
        byte[] result = new byte[this.output.remaining()];
        this.output.duplicate().get(result);
        return result;
    }

    /**
     * Gives what the call said, read as UTF-8.
     *
     * @return what the call wrote, decoded
     */
    public String text() {
        return new String(this.bytes(), StandardCharsets.UTF_8);
    }
}
