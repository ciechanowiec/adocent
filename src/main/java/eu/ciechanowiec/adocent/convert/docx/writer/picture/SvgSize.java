package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import lombok.experimental.UtilityClass;

/**
 * The size of an SVG picture, in the pixels of a screen.
 *
 * <p>The width and the height are the ones the root element states, as lengths rounded down to whole
 * pixels. A length the root does not state, or states as a percentage or in a form the writer cannot
 * read, is taken from the view box, whose four numbers count only when all of them are whole. A width
 * or a height counts only when it comes to at least one pixel. A picture whose width or height neither
 * tells is given the size a picture is given when nothing tells its size. A width or a height too
 * large to count in whole pixels stops the conversion rather than being read as some other size. Only
 * the opening of the root element is read, and no document type it declares is followed.
 */
@UtilityClass
final class SvgSize {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private static final Pattern WHOLE = Pattern.compile("-?[0-9]+");

    private static final int BOX = 4;

    private static final int BOX_WIDTH = 2;

    private static final int BOX_HEIGHT = 3;

    private static final String ROOT = "svg";

    /**
     * Reads the size of an SVG picture.
     *
     * @param bytes the bytes of the picture
     * @return the size
     * @throws ArithmeticException      naming the width or the height when it is too large to count
     * @throws IllegalArgumentException when the bytes hold no SVG picture
     */
    static PictureSize of(byte[] bytes) {
        try {
            XMLStreamReader reader = rooted(bytes);
            Optional<List<String>> box = attribute(reader, "viewBox").flatMap(SvgSize::box);
            Optional<Integer> width = attribute(reader, "width").flatMap(SvgSize::length)
                .or(() -> box.flatMap(numbers -> extent(numbers.get(BOX_WIDTH))));
            Optional<Integer> height = attribute(reader, "height").flatMap(SvgSize::length)
                .or(() -> box.flatMap(numbers -> extent(numbers.get(BOX_HEIGHT))));
            return width.flatMap(across -> height.map(down -> new PictureSize(across, down, Density.SCREEN)))
                .orElse(PictureSize.UNTOLD);
        } catch (XMLStreamException exception) {
            throw new IllegalArgumentException(exception.getMessage(), exception);
        }
    }

    /*
     * Reads the picture up to its root, which has to be an SVG element.
     */
    private static XMLStreamReader rooted(byte[] bytes) throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        XMLStreamReader reader = factory.createXMLStreamReader(new ByteArrayInputStream(bytes));
        int event = reader.getEventType();
        while (event != XMLStreamConstants.START_ELEMENT && reader.hasNext()) {
            event = reader.next();
        }
        if (event != XMLStreamConstants.START_ELEMENT || !ROOT.equals(reader.getLocalName())) {
            throw new IllegalArgumentException("its root is no <svg>");
        }
        return reader;
    }

    private static Optional<String> attribute(XMLStreamReader reader, String name) {
        return Optional.ofNullable(reader.getAttributeValue(null, name));
    }

    private static Optional<Integer> length(String value) {
        return PictureLength.parsed(value).filter(length -> !length.relative())
            .flatMap(length -> counted(length.pixels(), value));
    }

    private static Optional<List<String>> box(String value) {
        return Optional.of(value.strip()).map(WHITESPACE::split).map(Arrays::asList)
            .filter(numbers -> numbers.size() == BOX && numbers.stream().allMatch(WHOLE.asMatchPredicate()));
    }

    private static Optional<Integer> extent(String number) {
        return counted(Double.parseDouble(number), number);
    }

    /*
     * A count of whole pixels the picture states, counting only when it comes to at least one pixel.
     */
    private static Optional<Integer> counted(double pixels, String value) {
        if (pixels > Integer.MAX_VALUE) {
            throw new ArithmeticException(value);
        }
        return Optional.of((int) pixels).filter(whole -> whole > 0);
    }
}
