package eu.ciechanowiec.adocent.convert.pdf;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import lombok.SneakyThrows;

/**
 * The bytes of one PNG file, read and written chunk by chunk.
 *
 * <p>A PNG file opens with an eight-byte signature, and every chunk after it is its length, its type,
 * its data and a checksum over the type and the data.
 */
final class PngFile {

    private static final int SIGNATURE = 8;

    private static final int FIELD = 4;

    private static final int COLOR_TYPE_OFFSET = 25;

    private static final String PIXEL_DATA = "IDAT";

    private static final String END_OF_FILE = "IEND";

    private static final String TRANSPARENCY = "tRNS";

    private final byte[] content;

    private PngFile(byte[] content) {
        this.content = content.clone();
    }

    /**
     * Gives the bytes of the file.
     *
     * @return a copy of the bytes
     */
    byte[] bytes() {
        return this.content.clone();
    }

    /**
     * Saves a picture at the highest quality the writer offers, which it reaches by not compressing at all.
     *
     * @param picture the picture
     * @return the saved file
     */
    @SneakyThrows
    static PngFile uncompressed(BufferedImage picture) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("png").next();
        ImageWriteParam parameters = writer.getDefaultWriteParam();
        parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parameters.setCompressionQuality(1.0F);
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(saved)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(picture, null, null), parameters);
        } finally {
            writer.dispose();
        }
        return new PngFile(saved.toByteArray());
    }

    /**
     * Gives the color type the header of the file declares.
     *
     * @return the PNG color type
     */
    int colorType() {
        return this.content[COLOR_TYPE_OFFSET];
    }

    /**
     * Gives the pixel data the file stores: the data of every IDAT chunk, in order, joined.
     *
     * @return the stored pixel data
     */
    byte[] storedPixelData() {
        ByteBuffer file = ByteBuffer.wrap(this.content);
        ByteArrayOutputStream stored = new ByteArrayOutputStream();
        int offset = SIGNATURE;
        String type = "";
        while (!END_OF_FILE.equals(type)) {
            int length = file.getInt(offset);
            type = this.typeAt(offset);
            if (PIXEL_DATA.equals(type)) {
                stored.write(this.content, offset + 2 * FIELD, length);
            }
            offset += 3 * FIELD + length;
        }
        return stored.toByteArray();
    }

    /**
     * Gives the file with a tRNS chunk ahead of its pixel data, which names the color it shows transparent.
     *
     * @param data the data of the chunk
     * @return the file with the chunk
     */
    PngFile withTransparency(byte[] data) {
        byte[] chunk = transparencyChunk(data);
        int at = this.pixelDataStart();
        byte[] extended = Arrays.copyOf(this.content, this.content.length + chunk.length);
        System.arraycopy(chunk, 0, extended, at, chunk.length);
        System.arraycopy(this.content, at, extended, at + chunk.length, this.content.length - at);
        return new PngFile(extended);
    }

    private String typeAt(int offset) {
        return new String(this.content, offset + FIELD, FIELD, StandardCharsets.US_ASCII);
    }

    private static byte[] transparencyChunk(byte[] data) {
        byte[] named = TRANSPARENCY.getBytes(StandardCharsets.US_ASCII);
        CRC32 checksum = new CRC32();
        checksum.update(named);
        checksum.update(data);
        return ByteBuffer.allocate(3 * FIELD + data.length)
            .putInt(data.length).put(named).put(data).putInt((int) checksum.getValue())
            .array();
    }

    private int pixelDataStart() {
        ByteBuffer file = ByteBuffer.wrap(this.content);
        int offset = SIGNATURE;
        while (!PIXEL_DATA.equals(this.typeAt(offset))) {
            offset += 3 * FIELD + file.getInt(offset);
        }
        return offset;
    }
}
