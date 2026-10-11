package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

/**
 * Git's diagnostic bytes decoded into the single line an operational failure reports.
 *
 * @param file the captured standard error
 */
record GitDiagnostic(Path file) {

    String text() throws IOException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE);
        try (
            InputStream stream = Files.newInputStream(this.file());
            Reader reader = new InputStreamReader(stream, decoder)
        ) {
            StringWriter written = new StringWriter();
            reader.transferTo(written);
            return written.toString().lines().collect(Collectors.joining(" "));
        }
    }
}
