package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioMessage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.w3c.dom.Element;

/**
 * Numeric syntax and finite values in geometry fields, without inferring a rendered route.
 *
 * @param page   the page identity used in diagnostics
 * @param budget the shared processing and finding limits
 */
record DrawioGeometry(String page, DrawioBudget budget) {

    private static final Pattern NUMBER = Pattern.compile(
        "[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?"
    );

    private static final List<String> RECTANGLE = List.of("x", "y", "width", "height");

    private static final List<String> POINT = List.of("x", "y");

    private static final Map<String, List<String>> NESTED = Map.of(
        "mxPoint:sourcePoint", POINT, "mxPoint:targetPoint", POINT, "mxPoint:offset", POINT,
        "mxRectangle:alternateBounds", RECTANGLE
    );

    List<DrawioIssue> issues(DrawioCell cell) {
        this.budget().tick();
        return DrawioXml.children(cell.element(), "mxGeometry").stream()
            .filter(geometry -> "geometry".equals(geometry.getAttribute("as")))
            .flatMap(geometry -> this.geometry(cell, geometry)).toList();
    }

    private Stream<DrawioIssue> geometry(DrawioCell cell, Element geometry) {
        return Stream.concat(
            this.fields(cell, geometry, RECTANGLE),
            DrawioXml.children(geometry).stream().flatMap(child -> this.nested(cell, child))
        );
    }

    private Stream<DrawioIssue> nested(DrawioCell cell, Element child) {
        if (waypoints(child)) {
            return DrawioXml.children(child, "mxPoint").stream().flatMap(point -> this.fields(cell, point, POINT));
        }
        String key = child.getTagName() + ":" + child.getAttribute("as");
        return this.fields(cell, child, NESTED.getOrDefault(key, List.of()));
    }

    private static boolean waypoints(Element child) {
        return "Array".equals(child.getTagName()) && "points".equals(child.getAttribute("as"));
    }

    private Stream<DrawioIssue> fields(DrawioCell cell, Element element, List<String> names) {
        this.budget().tick();
        return names.stream().filter(element::hasAttribute)
            .filter(name -> invalid(element.getAttribute(name)) || negativeSize(cell, element, name))
            .map(name -> this.issue(cell, element, name));
    }

    private DrawioIssue issue(DrawioCell cell, Element element, String name) {
        this.budget().finding();
        return new DrawioIssue(
            "DrawioGeometry", Optional.of(this.page()), DiagramDrawioMessage.GEOMETRY,
            List.of(cell.id(), element.getTagName(), name)
        );
    }

    private static boolean invalid(String text) {
        return !NUMBER.matcher(text).matches() || !Double.isFinite(Double.parseDouble(text));
    }

    private static boolean negativeSize(DrawioCell cell, Element element, String name) {
        boolean dimension = Set.of("width", "height").contains(name) && "mxGeometry".equals(element.getTagName());
        if (!dimension) {
            return false;
        }
        boolean absolute = !"1".equals(element.getAttribute("relative")) && ordinary(cell.element());
        return absolute && negative(element.getAttribute(name));
    }

    private static boolean negative(String text) {
        String mantissa = text.split("[eE]", 2)[0];
        return text.startsWith("-") && mantissa.chars().anyMatch(character -> character >= '1' && character <= '9');
    }

    private static boolean ordinary(Element cell) {
        boolean vertex = "1".equals(cell.getAttribute("vertex"));
        boolean edge = "1".equals(cell.getAttribute("edge"));
        return vertex && !edge && Stream.of(cell.getAttribute("style").split(";")).allMatch(
            DrawioGeometry::ordinaryStyle
        );
    }

    private static boolean ordinaryStyle(String entry) {
        boolean shape = !entry.startsWith("shape=") || "shape=rectangle".equals(entry);
        boolean assignment = entry.contains("=") && shape;
        return entry.isEmpty() || assignment;
    }
}
