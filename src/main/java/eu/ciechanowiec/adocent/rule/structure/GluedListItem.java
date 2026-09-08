package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a list marker written on the line directly below a paragraph.
 *
 * <p>The rule reads both directions of the same mistake, because a blank line is what separates a
 * list from the prose around it at either end. A marker written under prose opens no list, and prose
 * written under an item is read as part of that item instead of as the paragraph it was written as.
 *
 * <p>The first item of a list is separated from the paragraph above it by a blank line, or it stands
 * under a heading, a delimiter, a block title, a block attribute list or another item. An item glued
 * onto a paragraph opens no list, so every continuation written under it reaches the reader as a
 * literal plus sign. A marker whose preceding line already belongs to an open list is a sibling item
 * rather than a glued start, so a list written over several lines is left alone.
 */
record GluedListItem() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("GluedListItem");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<List<StructureLine>> readings = new StructureReading(document).readings();
        SwallowedMarkup swallowed = SwallowedMarkup.of(document, readings.getFirst());
        Set<LinePlace> absorbed = new AbsorbedProse(document).all();
        return readings.stream()
            .flatMap(lines -> over(lines, swallowed, absorbed).stream())
            .toList();
    }

    /*
     * One reading of one document, which is the document itself as readily as a cell of a table in
     * it. A marker is reported only where the parse shows the renderer swallowed it, so a marker the
     * renderer opened a list with is left alone however it was written.
     */
    private static List<Finding> over(
        List<StructureLine> lines, SwallowedMarkup swallowed, Set<LinePlace> absorbed
    ) {
        return Stream.concat(
            IntStream.range(1, lines.size())
                .filter(at -> lines.get(at).markup())
                .filter(at -> new ListMarker(lines.get(at)).opensList())
                .filter(at -> glued(lines, at))
                .filter(at -> swallowed.swallowed(lines.get(at)))
                .mapToObj(at -> finding(lines.get(at))),
            lines.stream()
                .filter(StructureLine::markup)
                .filter(line -> absorbed.contains(LinePlace.of(line.written())))
                .map(GluedListItem::absorbed)
        ).toList();
    }

    private static boolean glued(List<StructureLine> lines, int at) {
        StructureLine previous = lines.get(at - 1);
        return !previous.excluded()
            && !new ListBoundary(previous).reached()
            && new MarkerAbove(lines).clear(at - 1);
    }

    private static Finding finding(StructureLine line) {
        return Finding.at(
            line.written(),
            "List item is glued to the paragraph above it with no blank line between them, so the "
                + "list opens no continuations and any `+` under it renders as literal text"
        );
    }

    private static Finding absorbed(StructureLine line) {
        return Finding.at(
            line.written(),
            "Prose is glued to the list item above it with no blank line between them, so the "
                + "renderer reads the prose as part of that item instead of as a paragraph"
        );
    }
}
