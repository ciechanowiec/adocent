package eu.ciechanowiec.adocent.rule.source.jpeg;

import eu.ciechanowiec.airness.Justification;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;
import org.jspecify.annotations.Nullable;

/**
 * Reads the one picture of a JPEG 2000 stream with the decoder adocent carries.
 *
 * <p>The stream is read to its end and decoded once, on the first question about the picture, and every
 * later question is answered from that picture until another stream is set. A reading asked for a part
 * of the picture, or for every second or third pixel of it, is cut from the decoded picture.
 */
@SuppressWarnings("regexpmultiline")
@Justification(
    "ImageIO accepts a decoder only as a subclass of ImageReader, and PDFBox finds a JPEG 2000 decoder only "
        + "through ImageIO"
)
public final class Jpeg2000Reader extends ImageReader {

    private static final int CHUNK = 1 << 16;

    private final List<BufferedImage> decoded;

    /**
     * Prepares a reader for the provider that made it.
     *
     * @param provider the provider
     */
    public Jpeg2000Reader(ImageReaderSpi provider) {
        super(provider);
        this.decoded = new ArrayList<>(1);
    }

    @Override
    public void setInput(Object input, boolean seekForwardOnly, boolean ignoreMetadata) {
        super.setInput(input, seekForwardOnly, ignoreMetadata);
        this.decoded.clear();
    }

    @Override
    public int getNumImages(boolean allowSearch) {
        return 1;
    }

    @Override
    public int getWidth(int imageIndex) throws IOException {
        return this.picture().getWidth();
    }

    @Override
    public int getHeight(int imageIndex) throws IOException {
        return this.picture().getHeight();
    }

    @Override
    public Iterator<ImageTypeSpecifier> getImageTypes(int imageIndex) throws IOException {
        return List.of(new ImageTypeSpecifier(this.picture())).iterator();
    }

    @Override
    @SuppressWarnings("AirnessNullIsNeverReturned")
    @Justification("ImageIO states absent metadata as null, and callers of every reader test for it")
    public @Nullable IIOMetadata getStreamMetadata() {
        return null;
    }

    @Override
    @SuppressWarnings("AirnessNullIsNeverReturned")
    @Justification("ImageIO states absent metadata as null, and callers of every reader test for it")
    public @Nullable IIOMetadata getImageMetadata(int imageIndex) {
        return null;
    }

    @Override
    public BufferedImage read(int imageIndex, @Nullable ImageReadParam asked) throws IOException {
        BufferedImage picture = this.picture();
        return Optional.ofNullable(asked).map(part -> section(picture, part)).orElse(picture);
    }

    private BufferedImage picture() throws IOException {
        if (this.decoded.isEmpty()) {
            this.decoded.add(OpenJpegModule.installed().decoded(this.bytes()).image());
        }
        return this.decoded.getFirst();
    }

    /*
     * The stream belongs to whoever set it, who closes it.
     */
    private byte[] bytes() throws IOException {
        if (!(this.getInput() instanceof ImageInputStream)) {
            throw new IOException("A JPEG 2000 picture is read only from an image input stream");
        }
        return all((ImageInputStream) this.getInput());
    }

    private static byte[] all(ImageInputStream stream) throws IOException {
        ByteArrayOutputStream read = new ByteArrayOutputStream();
        byte[] chunk = new byte[CHUNK];
        for (int length = stream.read(chunk); length > 0; length = stream.read(chunk)) {
            read.write(chunk, 0, length);
        }
        return read.toByteArray();
    }

    private static BufferedImage section(BufferedImage picture, ImageReadParam asked) {
        Rectangle whole = new Rectangle(picture.getWidth(), picture.getHeight());
        Rectangle region = Optional.ofNullable(asked.getSourceRegion()).map(whole::intersection).orElse(whole);
        int across = Math.max(1, asked.getSourceXSubsampling());
        int down = Math.max(1, asked.getSourceYSubsampling());
        return new PictureSection(region, across, down).of(picture);
    }
}
