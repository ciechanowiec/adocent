package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * PNG framing and checksums checked before the single recognized source payload is decoded.
 *
 * @param budget the boundaries of this asset
 */
record DrawioPng(DrawioBudget budget) {

    private static final byte[] SIGNATURE = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};

    private static final int FRAMING = 12;

    private static final int TYPE_BYTES = 4;

    private static final int HEADER_BYTES = 13;

    Optional<String> xml(byte[] bytes) {
        ByteBuffer buffer = buffer(bytes);
        List<DrawioPngChunk> chunks = this.chunks(buffer);
        List<DrawioPngChunk> models = chunks.stream().filter(DrawioPngChunk::model).toList();
        boolean identified = models.stream().anyMatch(DrawioPngChunk::supported);
        verified(chunks, identified);
        if (identified && models.size() > 1) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.PNG_PAYLOADS);
        }
        return models.stream().filter(DrawioPngChunk::supported)
            .map(chunk -> chunk.xml(this.budget())).findFirst();
    }

    private static ByteBuffer buffer(byte[] bytes) {
        boolean signature = bytes.length >= SIGNATURE.length
            && Arrays.equals(bytes, 0, SIGNATURE.length, SIGNATURE, 0, SIGNATURE.length);
        if (!signature) {
            throw new FailedRunException("Draw.io assessment could not read the PNG signature");
        }
        return ByteBuffer.wrap(bytes).position(SIGNATURE.length);
    }

    private static void verified(List<DrawioPngChunk> chunks, boolean identified) {
        if (!container(chunks) || chunks.stream().anyMatch(chunk -> !chunk.valid())) {
            throw corrupt(identified, DiagramDrawioReasonMessage.PNG_FRAMING);
        }
    }

    private List<DrawioPngChunk> chunks(ByteBuffer bytes) {
        List<DrawioPngChunk> chunks = new ArrayList<>();
        while (bytes.hasRemaining()) {
            this.budget().tick();
            chunks.add(chunk(bytes, chunks));
        }
        return List.copyOf(chunks);
    }

    private static DrawioPngChunk chunk(ByteBuffer bytes, List<DrawioPngChunk> previous) {
        if (bytes.remaining() < FRAMING) {
            throw corrupt(
                previous.stream().anyMatch(DrawioPngChunk::supported), DiagramDrawioReasonMessage.PNG_TRUNCATED
            );
        }
        long length = Integer.toUnsignedLong(bytes.getInt());
        byte[] type = new byte[TYPE_BYTES];
        bytes.get(type);
        if (length > bytes.remaining() - Integer.BYTES) {
            throw corrupt(previous.stream().anyMatch(DrawioPngChunk::supported), DiagramDrawioReasonMessage.PNG_LENGTH);
        }
        byte[] content = new byte[Math.toIntExact(length)];
        bytes.get(content);
        return new DrawioPngChunk(
            new String(type, StandardCharsets.ISO_8859_1), ByteBuffer.wrap(content),
            Integer.toUnsignedLong(bytes.getInt())
        );
    }

    private static boolean container(List<DrawioPngChunk> chunks) {
        if (chunks.isEmpty()) {
            return false;
        }
        boolean unique = chunks.stream().filter(chunk -> "IHDR".equals(chunk.type())).count() == 1
            && chunks.stream().filter(chunk -> "IEND".equals(chunk.type())).count() == 1;
        return framed(chunks) && unique && chunks.stream().anyMatch(chunk -> "IDAT".equals(chunk.type()));
    }

    private static boolean framed(List<DrawioPngChunk> chunks) {
        boolean header = "IHDR".equals(chunks.getFirst().type())
            && chunks.getFirst().content().remaining() == HEADER_BYTES;
        boolean trailer = "IEND".equals(chunks.getLast().type()) && chunks.getLast().content().remaining() == 0;
        return header && trailer;
    }

    private static DrawioMalformedException corrupt(boolean identified, DiagramDrawioReasonMessage detail) {
        if (!identified) {
            throw new FailedRunException(
                "Draw.io assessment could not inspect an image: " + WordingCatalog.carried().text(
                    detail, Language.ENGLISH
                )
            );
        }
        return new DrawioMalformedException(detail);
    }
}
