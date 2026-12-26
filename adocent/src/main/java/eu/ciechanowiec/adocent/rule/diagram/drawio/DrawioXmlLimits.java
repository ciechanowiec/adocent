package eu.ciechanowiec.adocent.rule.diagram.drawio;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLStreamReader;

/**
 * Explicit XML limits checked before constructing a tree, with operational refusal on exhaustion.
 */
final class DrawioXmlLimits {

    private static final String POINT = "mxPoint";

    private static final int DEPTH = 64;

    private static final int ELEMENTS = 250_000;

    private static final int ATTRIBUTES = 128;

    private static final int NAME = 256;

    private static final int POINTS = 50_000;

    private final DrawioBudget budget;

    private final AtomicInteger depth;

    private final AtomicInteger elements;

    private final AtomicInteger points;

    DrawioXmlLimits(DrawioBudget budget) {
        this.budget = budget;
        this.points = new AtomicInteger();
        this.elements = new AtomicInteger();
        this.depth = new AtomicInteger();
    }

    void start(XMLStreamReader reader) {
        this.budget.tick();
        DrawioBudget.atMost(this.depth.incrementAndGet(), DEPTH, "XML depth");
        DrawioBudget.atMost(this.elements.incrementAndGet(), ELEMENTS, "XML elements");
        DrawioBudget.atMost(
            reader.getAttributeCount() + reader.getNamespaceCount(), ATTRIBUTES, "XML attributes per element"
        );
        name(qualified(reader.getName()));
        IntStream.range(0, reader.getAttributeCount()).forEach(
            index -> name(qualified(reader.getAttributeName(index)))
        );
        IntStream.range(0, reader.getNamespaceCount()).forEach(
            index -> name("xmlns:" + Optional.ofNullable(reader.getNamespacePrefix(index)).orElse(""))
        );
        if (POINT.equals(reader.getLocalName())) {
            DrawioBudget.atMost(this.points.incrementAndGet(), POINTS, "points per XML layer");
        }
    }

    void end() {
        this.depth.decrementAndGet();
    }

    private static String qualified(QName name) {
        return name.getPrefix().isEmpty() ? name.getLocalPart() : name.getPrefix() + ":" + name.getLocalPart();
    }

    private static void name(String name) {
        DrawioBudget.atMost(name.length(), NAME, "XML name characters");
    }
}
