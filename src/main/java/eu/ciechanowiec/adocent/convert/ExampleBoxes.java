package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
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
 * <p>The examples are enclosed in the order the document writes them, so the document is read and
 * written once from its start to its end rather than once for every example. What lies before the
 * example being enclosed is final, and the example is looked for in the rest. A nested example is
 * measured against the whole document as written so far, and so is an example whose markers or
 * caption are not where the order puts them.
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

    private static final String PARAGRAPH_OPENING = "<w:p";

    private static final String LOST = "Pandoc did not retain a required DOCX example boundary";

    private static final XmlRewrite RUNS = new XmlRewrite("(?U)<w:r\\b[^>]*>.*?</w:r>");

    ExampleBoxes {
        boundaries = List.copyOf(boundaries);
    }

    ExampleBoxes(List<ExampleBoundary> boundaries) {
        this(boundaries, NumberingLevels.in(""));
    }

    /*
     * The marker names are written nowhere else, each of them once, and the examples are listed in
     * the order they open, so each marker is looked for from where the one before it was found.
     */
    @Override
    public String applied(String xml) {
        if (this.boundaries().isEmpty()) {
            return xml;
        }
        Pass pass = new Pass(xml, areas(xml), new StringBuilder(xml.length()));
        Progress progress = new Progress(xml, 0, 0, 0);
        for (ExampleBoundary boundary : this.boundaries()) {
            progress = this.advanced(pass, progress, boundary);
        }
        return whole(pass.done(), progress.source(), progress.from());
    }

    /*
     * Encloses one example, within the rest of the document when it opens outside the enclosing
     * example and its markers are where the order puts them, and within the whole document otherwise.
     */
    private Progress advanced(Pass pass, Progress progress, ExampleBoundary boundary) {
        int opening = position(pass.xml(), boundary.opening(), progress.opened());
        boolean nested = opening < progress.enclosingEnd();
        Optional<Enclosure> enclosure = nested ? Optional.empty() : this.enclosed(
            progress.source(), progress.from(), boundary, measured(progress.source(), pass.original(), boundary, false)
        );
        enclosure.ifPresent(found -> pass.done().append(found.written()));
        String source = enclosure.isPresent() ? progress.source() : this.rewritten(pass, progress, boundary, nested);
        int from = enclosure.map(Enclosure::end).orElse(0);
        return nested ? new Progress(source, from, progress.enclosingEnd(), progress.opened())
            : new Progress(source, from, position(pass.xml(), boundary.closing(), opening), opening);
    }

    private String rewritten(Pass pass, Progress progress, ExampleBoundary boundary, boolean nested) {
        String written = whole(pass.done(), progress.source(), progress.from());
        pass.done().setLength(0);
        return this.enclosed(written, boundary, measured(written, pass.original(), boundary, nested));
    }

    private static int position(String xml, String identity, int after) {
        int found = xml.indexOf(identity, after);
        return found < 0 ? xml.indexOf(identity) : found;
    }

    private static String whole(StringBuilder done, String source, int from) {
        return done + source.substring(from);
    }

    private static CodeBlockArea measured(
        String xml, Map<String, CodeBlockArea> original, ExampleBoundary boundary, boolean nested
    ) {
        Map<String, CodeBlockArea> measured = nested ? areas(xml) : original;
        return Optional.ofNullable(measured.get(boundary.opening())).orElseThrow(() -> new FailedRunException(LOST));
    }

    /*
     * Encloses the example within the rest of the document that starts at the given position. Nothing
     * is enclosed when a marker or the caption is not found in that rest, and the example is then
     * enclosed within the whole document instead.
     */
    private Optional<Enclosure> enclosed(String source, int from, ExampleBoundary boundary, CodeBlockArea area) {
        Optional<MatchResult> opening = nearby(source, boundary.opening(), from);
        Optional<MatchResult> closing = opening.flatMap(found -> nearby(source, boundary.closing(), found.end()));
        Optional<MatchResult> label = opening.filter(_ -> boundary.titled())
            .flatMap(found -> last(source, found.start() - PARAGRAPH_OPENING.length(), found.start()))
            .filter(found -> found.start() >= from);
        boolean unlabelled = boundary.titled() && label.isEmpty();
        if (closing.isEmpty() || unlabelled) {
            return Optional.empty();
        }
        MatchResult open = opening.orElseThrow();
        MatchResult close = closing.orElseThrow();
        String box = this.box(boundary, area, open, source.substring(open.end(), close.start()));
        String before = source.substring(from, label.map(MatchResult::start).orElse(open.start()));
        String caption = label.map(found -> labelled(found.group()) + source.substring(found.end(), open.start()))
            .orElse("");
        return Optional.of(new Enclosure(before + caption + box, close.end()));
    }

    private String enclosed(String xml, ExampleBoundary boundary, CodeBlockArea area) {
        MatchResult opening = marker(xml, boundary.opening());
        MatchResult closing = marker(xml, boundary.closing());
        if (closing.start() < opening.end()) {
            throw new FailedRunException("The DOCX example has no measurable area or ordered boundaries");
        }
        String before = xml.substring(0, opening.start());
        String box = this.box(boundary, area, opening, xml.substring(opening.end(), closing.start()));
        return (boundary.titled() ? caption(before) : before) + box + xml.substring(closing.end());
    }

    private String box(ExampleBoundary boundary, CodeBlockArea area, MatchResult opening, String content) {
        int indent = this.levels().indentOf(opening.group());
        if (area.width() <= indent) {
            throw new FailedRunException("The DOCX example has no measurable area or ordered boundaries");
        }
        return new ExampleBox(boundary.role(), area.width(), indent, area.inCell()).around(content);
    }

    /*
     * The marker is the paragraph its bookmark name is written in, so the paragraph is looked for
     * around the first place that name is written rather than among every paragraph before it.
     * Paragraphs of a document part do not nest, so the paragraph holding the name opens at the
     * nearest paragraph opening before it. Where none holds the name there, every paragraph is read.
     */
    private static MatchResult marker(String xml, String identity) {
        String name = named(identity);
        int at = xml.indexOf(name);
        return last(xml, at, xml.length()).filter(paragraph -> paragraph.end() >= at + name.length())
            .orElseGet(
                () -> WordTable.paragraphs().matcher(xml).results()
                    .filter(paragraph -> paragraph.group().contains(name))
                    .findFirst().orElseThrow(() -> new FailedRunException(LOST))
            );
    }

    private static Optional<MatchResult> nearby(String xml, String identity, int from) {
        String name = named(identity);
        int at = xml.indexOf(name, from);
        return at < 0 ? Optional.empty() : last(xml, at, xml.length())
            .filter(paragraph -> paragraph.start() >= from && paragraph.end() >= at + name.length());
    }

    private static String named(String identity) {
        return "w:name=\"" + identity + "\"";
    }

    /*
     * The paragraph that opens nearest before a position and closes before the limit. An element whose
     * name only begins like a paragraph's, such as the properties of one, opens none, so the search
     * steps back over it. A position before every paragraph has none.
     */
    private static Optional<MatchResult> last(String xml, int before, int limit) {
        Matcher paragraph = WordTable.paragraphs().matcher(xml);
        int at = before < 0 ? -1 : xml.lastIndexOf(PARAGRAPH_OPENING, before);
        while (at >= 0) {
            if (paragraph.region(at, limit).lookingAt()) {
                return Optional.of(paragraph.toMatchResult());
            }
            at = xml.lastIndexOf(PARAGRAPH_OPENING, at - 1);
        }
        return Optional.empty();
    }

    private static String caption(String before) {
        MatchResult last = last(before, before.length(), before.length())
            .orElseGet(() -> WordTable.paragraphs().matcher(before).results().toList().getLast());
        return before.substring(0, last.start()) + labelled(last.group()) + before.substring(last.end());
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
    private static String labelled(String paragraph) {
        String kept = paragraph.contains("<w:keepNext") ? paragraph
            : ParagraphProperties.opening(paragraph, "<w:keepNext />");
        return EdgeSpacing.set(sized(kept), "after", LABEL_GAP);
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

    /*
     * The document as Pandoc wrote it, the areas measured in it, and the final part written so far.
     */
    private record Pass(String xml, Map<String, CodeBlockArea> original, StringBuilder done) {
    }

    /*
     * The document still being enclosed and where its unwritten rest starts, with where the enclosing
     * example closes and opens in the document as Pandoc wrote it.
     */
    private record Progress(String source, int from, int enclosingEnd, int opened) {
    }

    /*
     * What an example enclosed within the rest of the document is written as, and where in the rest
     * the part it replaces ends.
     */
    private record Enclosure(String written, int end) {
    }
}
