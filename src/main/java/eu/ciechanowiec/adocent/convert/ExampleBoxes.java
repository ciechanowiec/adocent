package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Recognized source examples enclosed after ordinary table corrections and before content fitting.
 *
 * <p>Private marker paragraphs are removed, while author bookmarks and relationships remain intact.
 * Outer examples are enclosed first so nested examples read their actual containing cell width
 * and paragraph indentation after the enclosing box has supplied its own offset.
 * Missing markers fail conversion instead of publishing an unbounded or partially boxed document.
 *
 * @param boundaries the exact markers introduced for this conversion
 * @param levels     the corrected list columns
 */
record ExampleBoxes(List<ExampleBoundary> boundaries, NumberingLevels levels) implements PartTransform {

    ExampleBoxes {
        boundaries = List.copyOf(boundaries);
    }

    ExampleBoxes(List<ExampleBoundary> boundaries) {
        this(boundaries, NumberingLevels.in(""));
    }

    @Override
    public String applied(String xml) {
        if (this.boundaries().isEmpty()) {
            return xml;
        }
        Map<String, CodeBlockArea> original = areas(xml);
        String written = xml;
        int enclosingEnd = 0;
        for (ExampleBoundary boundary : this.boundaries()) {
            boolean nested = xml.indexOf(boundary.opening()) < enclosingEnd;
            CodeBlockArea area = measured(written, original, boundary, nested);
            written = this.enclosed(written, boundary, area);
            if (!nested) {
                enclosingEnd = xml.indexOf(boundary.closing());
            }
        }
        return written;
    }

    private static CodeBlockArea measured(
        String xml, Map<String, CodeBlockArea> original, ExampleBoundary boundary, boolean nested
    ) {
        Map<String, CodeBlockArea> measured = nested ? areas(xml) : original;
        return Optional.ofNullable(measured.get(boundary.opening())).orElseThrow(
            () -> new FailedRunException("Pandoc did not retain a required DOCX example boundary")
        );
    }

    private String enclosed(String xml, ExampleBoundary boundary, CodeBlockArea area) {
        MatchResult opening = marker(xml, boundary.opening());
        MatchResult closing = marker(xml, boundary.closing());
        int indent = this.levels().indentOf(opening.group());
        if (area.width() <= indent || closing.start() < opening.end()) {
            throw new FailedRunException("The DOCX example has no measurable area or ordered boundaries");
        }
        String before = xml.substring(0, opening.start());
        String content = xml.substring(opening.end(), closing.start());
        return (boundary.titled() ? caption(before) : before)
            + new ExampleBox(boundary.role(), area.width(), indent, area.inCell()).around(content)
            + xml.substring(closing.end());
    }

    private static MatchResult marker(String xml, String identity) {
        return WordTable.paragraphs().matcher(xml).results()
            .filter(paragraph -> paragraph.group().contains("w:name=\"" + identity + "\""))
            .findFirst().orElseThrow(
                () -> new FailedRunException("Pandoc did not retain a required DOCX example boundary")
            );
    }

    private static String caption(String before) {
        List<MatchResult> paragraphs = WordTable.paragraphs().matcher(before).results().toList();
        MatchResult last = paragraphs.getLast();
        String paragraph = last.group();
        String kept = paragraph.contains("<w:keepNext") ? paragraph
            : ParagraphProperties.opening(paragraph, "<w:keepNext />");
        return before.substring(0, last.start()) + kept + before.substring(last.end());
    }

    private static Map<String, CodeBlockArea> areas(String xml) {
        Map<String, CodeBlockArea> areas = new HashMap<>();
        CodeBlockArea.in(xml).forEach(area -> bookmarks(area, areas));
        return areas;
    }

    private static void bookmarks(CodeBlockArea area, Map<String, CodeBlockArea> areas) {
        NodeList bookmarks = area.paragraph().getElementsByTagName("w:bookmarkStart");
        for (int index = 0; index < bookmarks.getLength(); index++) {
            Element bookmark = (Element) bookmarks.item(index);
            areas.put(bookmark.getAttribute("w:name"), area);
        }
    }
}
