package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.rule.source.jpeg.Jpeg2000Reader;
import eu.ciechanowiec.airness.Justification;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import javax.imageio.ImageReader;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;

/**
 * Offers the JPEG 2000 decoder adocent carries to every reader of pictures in the process, PDFBox among
 * them, which renders a picture stored as JPEG 2000 as nothing when no reader of the format is offered.
 *
 * <p>The runtime finds this offer through the service declaration beside the classes, as it finds the
 * other image plugins, and asks it whether it reads a given stream by the first bytes of the stream: a
 * JP2 file opens with its signature box and a J2K codestream with its start-of-codestream marker.
 */
@SuppressWarnings("regexpmultiline")
@Justification(
    "ImageIO accepts a decoder only as a subclass of ImageReaderSpi, and PDFBox finds a JPEG 2000 decoder only "
        + "through ImageIO"
)
public final class Jpeg2000ReaderSpi extends ImageReaderSpi {

    private static final String[] NAMES = {"jpeg2000", "JPEG2000", "jpeg 2000", "JPEG 2000"};

    private static final String[] SUFFIXES = {"jp2", "j2k", "jpf", "jpx"};

    private static final String[] MEDIA_TYPES = {"image/jp2", "image/jpx"};

    private static final int OPENING = 12;

    private static final int MARKER = 0xFF;

    private static final int START_OF_CODESTREAM = 0x4F;

    private static final byte[] SIGNATURE = {'j', 'P', ' ', ' '};

    private static final int SIGNATURE_AT = 4;

    /**
     * Describes the decoder, as the service declaration instantiates it.
     */
    public Jpeg2000ReaderSpi() {
        super(
            "adocent", "1", NAMES.clone(), SUFFIXES.clone(), MEDIA_TYPES.clone(), Jpeg2000Reader.class.getName(),
            new Class<?>[] {ImageInputStream.class}, new String[0], false, "", "", new String[0], new String[0],
            false, "", "", new String[0], new String[0]
        );
    }

    @Override
    public boolean canDecodeInput(Object source) throws IOException {
        return source instanceof ImageInputStream stream && opened(stream);
    }

    @Override
    public ImageReader createReaderInstance(Object extension) {
        return new Jpeg2000Reader(this);
    }

    @Override
    public String getDescription(Locale locale) {
        return "JPEG 2000 reader running OpenJPEG as WebAssembly";
    }

    private static boolean opened(ImageInputStream stream) throws IOException {
        byte[] opening = new byte[OPENING];
        stream.mark();
        try {
            return stream.read(opening) == OPENING && (codestream(opening) || file(opening));
        } finally {
            stream.reset();
        }
    }

    private static boolean codestream(byte[] opening) {
        return (opening[0] & MARKER) == MARKER && opening[1] == START_OF_CODESTREAM;
    }

    private static boolean file(byte[] opening) {
        return Arrays.equals(
            opening, SIGNATURE_AT, SIGNATURE_AT + SIGNATURE.length, SIGNATURE, 0, SIGNATURE.length
        );
    }
}
