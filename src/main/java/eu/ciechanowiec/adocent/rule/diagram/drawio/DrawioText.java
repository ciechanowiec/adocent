package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * Explicit UTF-8, URI and DEFLATE layers used by the supported containers.
 *
 * @param budget the boundaries shared by these layers
 */
record DrawioText(DrawioBudget budget) {

    private static final Pattern INVALID_ESCAPE = Pattern.compile("%(?![0-9A-Fa-f]{2})");

    private static final Pattern ESCAPES = Pattern.compile("(?:%[0-9A-Fa-f]{2})+");

    String utf8(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.UTF8, exception);
        }
    }

    String uri(String text) {
        if (INVALID_ESCAPE.matcher(text).find()) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.URI_ENCODING);
        }
        Matcher escaped = ESCAPES.matcher(text);
        StringBuilder decoded = new StringBuilder();
        while (escaped.find()) {
            byte[] bytes = HexFormat.of().parseHex(escaped.group().replace("%", ""));
            escaped.appendReplacement(decoded, Matcher.quoteReplacement(this.utf8(bytes)));
        }
        escaped.appendTail(decoded);
        return decoded.toString();
    }

    String page(String encoded) {
        try {
            byte[] compressed = Base64.getDecoder().decode(encoded.strip());
            return this.uri(this.inflate(compressed, true));
        } catch (IllegalArgumentException exception) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.BASE64, exception);
        }
    }

    String inflate(byte[] compressed, boolean raw) {
        try (
            Inflater inflater = new Inflater(raw);
            ByteArrayInputStream bytes = new ByteArrayInputStream(compressed);
            InflaterInputStream stream = new InflaterInputStream(bytes, inflater)
        ) {
            byte[] expanded = stream.readNBytes(DrawioBudget.TEXT_BYTES + 1);
            this.budget().expanded(expanded.length);
            if (!inflater.finished() || inflater.getRemaining() != 0 || bytes.available() != 0) {
                throw new DrawioMalformedException(DiagramDrawioReasonMessage.TRAILING_DATA);
            }
            return this.utf8(expanded);
        } catch (IOException exception) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.COMPRESSED_DATA, exception);
        }
    }
}
