package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.zip.CRC32;

/**
 * One bounded PNG chunk, kept until all container checks have passed.
 *
 * @param type     the four-byte chunk type
 * @param content  its exact bytes
 * @param checksum the declared CRC
 */
record DrawioPngChunk(String type, ByteBuffer content, long checksum) {

    private static final byte[] KEY = "mxGraphModel\0".getBytes(StandardCharsets.ISO_8859_1);

    DrawioPngChunk {
        content = content.asReadOnlyBuffer();
    }

    @Override
    public ByteBuffer content() {
        return this.content.asReadOnlyBuffer();
    }

    boolean model() {
        return Set.of("zTXt", "tEXt", "iTXt").contains(this.type()) && this.content.remaining() >= KEY.length
            && IntStream.range(0, KEY.length).allMatch(index -> this.content.get(index) == KEY[index]);
    }

    boolean supported() {
        return this.model() && "zTXt".equals(this.type());
    }

    boolean valid() {
        CRC32 crc = new CRC32();
        crc.update(this.type().getBytes(StandardCharsets.ISO_8859_1));
        crc.update(this.content());
        return crc.getValue() == this.checksum();
    }

    String xml(DrawioBudget budget) {
        if (this.content.remaining() <= KEY.length || this.content.get(KEY.length) != 0) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.PNG_COMPRESSION);
        }
        byte[] compressed = new byte[this.content.remaining() - KEY.length - 1];
        this.content.get(KEY.length + 1, compressed);
        DrawioText text = new DrawioText(budget);
        return text.uri(text.inflate(compressed, false));
    }
}
