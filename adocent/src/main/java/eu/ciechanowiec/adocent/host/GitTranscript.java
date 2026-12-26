package eu.ciechanowiec.adocent.host;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

/**
 * Every byte one call of Git wrote, and the code it ended with.
 *
 * <p>Nothing is decoded on the way in, because a caller reading objects out of a repository asks for
 * bytes that are no text, and each caller reads what Git said on standard error the way its own
 * diagnostics are reported.
 *
 * @param answer what Git wrote to standard output and the exit code it returned
 * @param errors the bytes Git wrote to standard error
 */
public record GitTranscript(ExternalAnswer answer, ByteBuffer errors) {

    /**
     * Keeps the bytes Git wrote out of reach of whoever handed them over.
     */
    public GitTranscript {
        errors = errors.asReadOnlyBuffer();
    }

    @Override
    public ByteBuffer errors() {
        return this.errors.asReadOnlyBuffer();
    }

    /*
     * Standard error is read as UTF-8 that has to be well-formed, so a reply never states a reason
     * that was not what Git wrote.
     */
    GitReply reply() throws CharacterCodingException {
        String said = StandardCharsets.UTF_8.newDecoder().decode(this.errors()).toString();
        return new GitReply(this.answer().code(), this.answer().text(), said);
    }
}
