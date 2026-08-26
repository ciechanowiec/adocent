package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Rejects a list marker written on the line directly below a paragraph.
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
        List<StructureLine> lines = new StructureReading(document).lines();
        return IntStream.range(1, lines.size())
            .filter(at -> lines.get(at).markup())
            .filter(at -> new ListMarker(lines.get(at)).opensList())
            .filter(at -> glued(lines, at))
            .mapToObj(at -> finding(lines.get(at)))
            .toList();
    }

    private static boolean glued(List<StructureLine> lines, int at) {
        StructureLine previous = lines.get(at - 1);
        return !previous.excluded()
            && !new ListBoundary(previous).reached()
            && !new MarkerAbove(lines).from(at - 1);
    }

    private static Finding finding(StructureLine line) {
        return Finding.at(
            line.written(),
            "List item is glued to the paragraph above it with no blank line between them, so the "
                + "list opens no continuations and any `+` under it renders as literal text"
        );
    }
}
