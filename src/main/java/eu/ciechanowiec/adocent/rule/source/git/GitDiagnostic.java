package eu.ciechanowiec.adocent.rule.source.git;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/**
 * Git's diagnostic bytes decoded into the single line an operational failure reports.
 *
 * <p>Bytes that are not UTF-8 are replaced rather than refused, so a diagnostic is reported whatever
 * Git wrote.
 *
 * @param bytes the captured standard error
 */
record GitDiagnostic(ByteBuffer bytes) {

    GitDiagnostic {
        bytes = bytes.asReadOnlyBuffer();
    }

    String text() {
        return StandardCharsets.UTF_8.decode(this.bytes().duplicate()).toString().lines()
            .collect(Collectors.joining(" "));
    }
}
