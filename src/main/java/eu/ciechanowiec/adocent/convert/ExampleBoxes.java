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

    /*
     * The size every label of the document is set at, given in half points.
     */
    private static final String LABEL_SIZE = "<w:sz w:val=\"19\" /><w:szCs w:val=\"19\" />";

    private static final String RUN_CLOSING = "</w:rPr>";

    private static final String RUN_OPENING = "<w:rPr>";

    /*
     * The room between a label and the box it names, in twentieths of a point.
     */
    private static final String LABEL_GAP = "40";

    private static final XmlRewrite RUNS = new XmlRewrite("(?U)<w:r\\b[^>]*>.*?</w:r>");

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

    /*
     * The label of an example is kept with the box it names and set at the size every other label of
     * the document is set at. It keeps its own upright face and colour, the icon and the box having
     * named it already, so only the size is written.
     *
     * The room under it is closed to the air a label is given rather than the air a paragraph is
     * given, because the label and the box beneath it are one object and the gap of a paragraph
     * reads as a break between two.
     */
    private static String caption(String before) {
        List<MatchResult> paragraphs = WordTable.paragraphs().matcher(before).results().toList();
        MatchResult last = paragraphs.getLast();
        String paragraph = last.group();
        String kept = paragraph.contains("<w:keepNext") ? paragraph
            : ParagraphProperties.opening(paragraph, "<w:keepNext />");
        return before.substring(0, last.start()) + EdgeSpacing.set(sized(kept), "after", LABEL_GAP)
            + before.substring(last.end());
    }

    /*
     * The size closes the properties of each run, which is where the size of one is written relative
     * to the ink and the weight named before it. A run that says nothing about itself has properties
     * opened for it: the label of an example arrives bare, and a size written nowhere is no size.
     */
    private static String sized(String paragraph) {
        return paragraph.contains(LABEL_SIZE) ? paragraph : RUNS.in(paragraph, run -> resized(run.group()));
    }

    private static String resized(String run) {
        if (run.contains(RUN_CLOSING)) {
            return XmlRewrite.once(run, RUN_CLOSING, LABEL_SIZE + RUN_CLOSING);
        }
        int opening = run.indexOf('>') + 1;
        return run.substring(0, opening) + RUN_OPENING + LABEL_SIZE + RUN_CLOSING + run.substring(opening);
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
