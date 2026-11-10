package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.jspecify.annotations.Nullable;

/**
 * An SVG image, read event by event for the draw.io source its root may carry, without building a
 * tree.
 *
 * <p>Drawing programs often name the SVG document type by its public and system identifiers alone.
 * The reader neither supports nor fetches a document type, so such a declaration changes nothing an
 * image says and is passed over in an image that carries no source. A declaration with an internal
 * subset can declare entities, so it is refused, and so are an entity reference and a document type
 * of any kind in an image that carries source.
 */
final class DrawioSvg {

    private static final String SVG = "svg";

    private static final String CONTENT = "content";

    private static final String SUBSET = "[";

    private static final String NONE = "";

    private final DrawioBudget budget;

    private final DrawioXmlLimits limits;

    private final AtomicBoolean typed;

    private final AtomicBoolean rooted;

    private final Collection<String> content;

    /**
     * Prepares the reading of one image.
     *
     * @param budget the boundaries of the whole asset
     */
    DrawioSvg(DrawioBudget budget) {
        this.budget = budget;
        this.limits = new DrawioXmlLimits(budget);
        this.typed = new AtomicBoolean();
        this.rooted = new AtomicBoolean();
        this.content = new ArrayList<>();
    }

    /**
     * Reads the whole image and answers the source its root carries.
     *
     * @param reader the reader, standing before the first event of the image
     * @return the content attribute of an {@code svg} root, or nothing when the image carries none
     * @throws XMLStreamException when the image is not well-formed markup
     */
    Optional<String> content(XMLStreamReader reader) throws XMLStreamException {
        while (reader.hasNext()) {
            this.read(reader, reader.next());
        }
        Optional<String> carried = this.content.stream().findFirst();
        if (this.typed.get() && carried.isPresent()) {
            throw new FailedRunException("Draw.io assessment refuses XML document types in images that carry source");
        }
        return carried;
    }

    private void read(XMLStreamReader reader, int event) {
        switch (event) {
            case XMLStreamConstants.START_ELEMENT -> this.started(reader);
            case XMLStreamConstants.END_ELEMENT -> this.limits.end();
            case XMLStreamConstants.DTD -> this.typed(reader.getText());
            case XMLStreamConstants.ENTITY_REFERENCE ->
                throw new FailedRunException("Draw.io assessment refuses XML entity references");
            default -> this.budget.tick();
        }
    }

    /*
     * The first element is the root, and only an svg root written without a prefix carries source,
     * in its content attribute written without a prefix.
     */
    private void started(XMLStreamReader reader) {
        this.limits.start(reader);
        if (!this.rooted.getAndSet(true) && unprefixed(reader.getPrefix()) && SVG.equals(reader.getLocalName())) {
            IntStream.range(0, reader.getAttributeCount())
                .filter(index -> unprefixed(reader.getAttributePrefix(index)))
                .filter(index -> CONTENT.equals(reader.getAttributeLocalName(index)))
                .mapToObj(reader::getAttributeValue)
                .findFirst()
                .ifPresent(this.content::add);
        }
    }

    private void typed(String declaration) {
        this.budget.tick();
        if (declaration.contains(SUBSET)) {
            throw new FailedRunException("Draw.io assessment refuses XML document types with an internal subset");
        }
        this.typed.set(true);
    }

    private static boolean unprefixed(@Nullable String prefix) {
        return Optional.ofNullable(prefix).orElse(NONE).isEmpty();
    }
}
