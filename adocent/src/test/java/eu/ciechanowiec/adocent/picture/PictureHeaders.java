package eu.ciechanowiec.adocent.picture;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;

/**
 * The headers of pictures, written with the sizes and densities a test asks for.
 *
 * <p>Only what a reader of the size of a picture reads is written: the signature, the header that
 * states the size and the segments or chunks that state the density. No pixel data follows them.
 *
 * @param directory the directory the pictures are written into
 */
public record PictureHeaders(Path directory) {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8};

    private static final byte[] SCAN = {(byte) 0xFF, (byte) 0xDA};

    private static final int MARKER = 0xFF;

    private static final int JFIF = 0xE0;

    private static final int EXIF = 0xE1;

    private static final int HUFFMAN_TABLES = 0xC4;

    private static final int FRAME = 0xC0;

    private static final int HEADER = 13;

    private static final int PHYSICAL = 9;

    private static final int JFIF_LENGTH = 14;

    private static final int FRAME_LENGTH = 6;

    private static final int GIF_LENGTH = 10;

    private static final int CHUNK_FRAME = 12;

    private static final int SEGMENT_FRAME = 4;

    private static final int ENTRY = 12;

    private static final int RATIONALS = 16;

    private static final short TIFF = 42;

    private static final short HORIZONTAL = 0x011A;

    private static final short VERTICAL = 0x011B;

    private static final short UNIT = 0x0128;

    private static final short RATIONAL = 5;

    private static final short SHORT = 3;

    /**
     * Writes a PNG picture.
     *
     * @param name     the name of the file
     * @param size     the width and the height, in pixels
     * @param perMetre the pixels to the metre across and down, or none
     * @param unit     the unit of the physical dimensions, one for the metre
     * @return the file
     */
    @SneakyThrows
    public Path png(String name, int[] size, int[] perMetre, int unit) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(PNG);
        bytes.write(chunk("IHDR", ByteBuffer.allocate(HEADER).putInt(size[0]).putInt(size[1]).array()));
        if (perMetre.length > 0) {
            ByteBuffer physical = ByteBuffer.allocate(PHYSICAL).putInt(perMetre[0]).putInt(perMetre[1]);
            bytes.write(chunk("pHYs", physical.put((byte) unit).array()));
        }
        bytes.write(chunk("IDAT", new byte[0]));
        bytes.write(chunk("IEND", new byte[0]));
        return Files.write(this.directory().resolve(name), bytes.toByteArray());
    }

    /**
     * Writes a PNG picture that states its density only after a text chunk of the given length, so a
     * reader that looks for the density reads past the head of the file.
     *
     * @param name     the name of the file
     * @param size     the width and the height, in pixels
     * @param text     the length of the text chunk, in bytes
     * @param perMetre the pixels to the metre across and down
     */
    @SneakyThrows
    public void annotatedPng(String name, int[] size, int text, int... perMetre) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(PNG);
        bytes.write(chunk("IHDR", ByteBuffer.allocate(HEADER).putInt(size[0]).putInt(size[1]).array()));
        bytes.write(chunk("tEXt", new byte[text]));
        ByteBuffer physical = ByteBuffer.allocate(PHYSICAL).putInt(perMetre[0]).putInt(perMetre[1]);
        bytes.write(chunk("pHYs", physical.put((byte) 1).array()));
        bytes.write(chunk("IDAT", new byte[0]));
        bytes.write(chunk("IEND", new byte[0]));
        Files.write(this.directory().resolve(name), bytes.toByteArray());
    }

    /**
     * Writes a GIF picture.
     *
     * @param name   the name of the file
     * @param width  the width, in pixels
     * @param height the height, in pixels
     * @return the file
     */
    @SneakyThrows
    public Path gif(String name, int width, int height) {
        ByteBuffer header = ByteBuffer.allocate(GIF_LENGTH).order(ByteOrder.LITTLE_ENDIAN);
        header.put("GIF89a".getBytes(StandardCharsets.US_ASCII)).putShort((short) width).putShort((short) height);
        return Files.write(this.directory().resolve(name), header.array());
    }

    /**
     * Writes a JPEG picture.
     *
     * @param name    the name of the file
     * @param size    the width and the height, in pixels
     * @param density the units and the density across and down its JFIF header states
     * @param exif    the Exif data, empty for none
     * @return the file
     */
    @SneakyThrows
    public Path jpeg(String name, int[] size, int[] density, byte[] exif) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(JPEG);
        ByteBuffer jfif = ByteBuffer.allocate(JFIF_LENGTH).put("JFIF\0".getBytes(StandardCharsets.US_ASCII))
            .put((byte) 1).put((byte) 1).put((byte) density[0]).putShort((short) density[1])
            .putShort((short) density[2]);
        bytes.write(segment(JFIF, jfif.array()));
        if (exif.length > 0) {
            bytes.write(segment(EXIF, exif));
        }
        return this.framed(name, size, bytes);
    }

    /**
     * Writes a JPEG picture whose application segments of the JFIF and the Exif kind carry other data,
     * as an extension of JFIF and XMP metadata do.
     *
     * @param name the name of the file
     * @param size the width and the height, in pixels
     * @return the file
     */
    @SneakyThrows
    Path foreignJpeg(String name, int... size) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(JPEG);
        bytes.write(segment(JFIF, "JFXX\0\u0010".getBytes(StandardCharsets.US_ASCII)));
        bytes.write(segment(EXIF, "http://ns.adobe.com/xap/1.0/\0".getBytes(StandardCharsets.US_ASCII)));
        return this.framed(name, size, bytes);
    }

    /*
     * Closes the segments written so far with a table, a frame stating the size and the start of the
     * scan, and writes the picture.
     */
    @SneakyThrows
    private Path framed(String name, int[] size, ByteArrayOutputStream bytes) {
        bytes.write(segment(HUFFMAN_TABLES, new byte[] {0}));
        ByteBuffer frame = ByteBuffer.allocate(FRAME_LENGTH).put((byte) Byte.SIZE).putShort((short) size[1])
            .putShort((short) size[0]).put((byte) 1);
        bytes.write(segment(FRAME, frame.array()));
        bytes.write(SCAN);
        return Files.write(this.directory().resolve(name), bytes.toByteArray());
    }

    /**
     * Writes an SVG picture, declaring its document type the way drawing programs declare it.
     *
     * @param name       the name of the file
     * @param attributes the attributes of its root
     * @return the file
     */
    @SneakyThrows
    public Path svg(String name, String attributes) {
        return Files.writeString(
            this.directory().resolve(name),
            "<?xml version=\"1.0\"?>\n<!DOCTYPE svg PUBLIC \"-//W3C//DTD SVG 1.1//EN\" "
                + "\"http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd\">\n"
                + "<svg xmlns=\"http://www.w3.org/2000/svg\" " + attributes + "><rect/></svg>\n"
        );
    }

    /**
     * Writes Exif data stating a resolution.
     *
     * @param order      the order of the bytes of its numbers
     * @param resolution the numerator and the denominator of the resolution, across and down alike
     * @param unit       the resolution unit, two for the inch, or none
     * @return the Exif data
     */
    static byte[] exif(ByteOrder order, int[] resolution, int... unit) {
        int entries = 2 + unit.length;
        int data = Long.BYTES + Short.BYTES + ENTRY * entries + Integer.BYTES;
        ByteBuffer tiff = ByteBuffer.allocate(data + RATIONALS).order(order);
        String mark = order == ByteOrder.LITTLE_ENDIAN ? "II" : "MM";
        tiff.put(mark.getBytes(StandardCharsets.US_ASCII)).putShort(TIFF).putInt(Long.BYTES).putShort((short) entries);
        tiff.putShort(HORIZONTAL).putShort(RATIONAL).putInt(1).putInt(data);
        tiff.putShort(VERTICAL).putShort(RATIONAL).putInt(1).putInt(data + Long.BYTES);
        if (unit.length > 0) {
            tiff.putShort(UNIT).putShort(SHORT).putInt(1).putShort((short) unit[0]).putShort((short) 0);
        }
        tiff.putInt(0).putInt(resolution[0]).putInt(resolution[1]).putInt(resolution[0]).putInt(resolution[1]);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.writeBytes("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        bytes.writeBytes(tiff.array());
        return bytes.toByteArray();
    }

    private static byte[] chunk(String type, byte[] data) {
        return ByteBuffer.allocate(CHUNK_FRAME + data.length).putInt(data.length)
            .put(type.getBytes(StandardCharsets.US_ASCII)).put(data).putInt(0).array();
    }

    private static byte[] segment(int kind, byte[] data) {
        return ByteBuffer.allocate(SEGMENT_FRAME + data.length).put((byte) MARKER).put((byte) kind)
            .putShort((short) (data.length + 2)).put(data).array();
    }
}
